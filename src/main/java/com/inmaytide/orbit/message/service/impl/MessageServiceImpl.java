package com.inmaytide.orbit.message.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.inmaytide.orbit.framework.core.domain.Entity;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.message.configuration.ApplicationProperties;
import com.inmaytide.orbit.message.configuration.ErrorCode;
import com.inmaytide.orbit.message.constants.SendStatus;
import com.inmaytide.orbit.message.domain.Message;
import com.inmaytide.orbit.message.domain.MessageRecipient;
import com.inmaytide.orbit.message.repository.MessageRepository;
import com.inmaytide.orbit.message.service.MessageService;
import com.inmaytide.orbit.message.service.RecipientService;
import com.inmaytide.orbit.message.domain.MessageCreateRequest;
import com.inmaytide.orbit.message.domain.MessageDispatchDTO;
import com.inmaytide.orbit.message.domain.MyMessagePagingQuery;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author inmaytide
 * @since 2024/2/28
 */
@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final MessageRepository repository;

    private final ApplicationProperties properties;

    private final RecipientService recipientService;

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public void create(MessageCreateRequest message) {
        if (CollectionUtils.isEmpty(message.getRecipients())) {
            throw new ProblemDetailsException(ErrorCode.MESSAGE_RECIPIENTS_NOT_EMPTY);
        }
        repository.insert(message);
        recipientService.batchCreate(message.getRecipients().stream().peek(e -> e.setMessageId(message.getId())).collect(Collectors.toList()));
    }

    @Override
    public PageResult<Message> pagination(MyMessagePagingQuery query) {
        var page = repository.selectPage(query.<Message>toPage(),
                query.toWrapper().orderByDesc(Message::getCreatedAt, Message::getId));
        var states = recipientService.inboxStates(page.getRecords().stream().map(Message::getId).toList());
        page.getRecords().forEach(item -> item.setReadStatus(states.get(item.getId())));
        return PageResult.<Message>withQuery(query).total(page.getTotal()).elements(page.getRecords()).build();
    }

    @Override
    public long unreadCount() {
        var query = new MyMessagePagingQuery();
        query.setReadingStatuses("UNREAD");
        return repository.selectCount(query.toWrapper());
    }

    @Override
    public List<MessageDispatchDTO> findDispatchableMessages() {
        LambdaQueryWrapper<Message> wrapper = new LambdaQueryWrapper<>();
        String subSQL = """
                id IN (SELECT message_id FROM message_recipient
                       WHERE send_status = {0} OR (send_status = {1} AND failure_count < {2}))
                """;
        wrapper.apply(subSQL, SendStatus.PENDING, SendStatus.FAILURE, properties.getMaximumNumberOfExternalMessageResends());
        List<Message> messages = repository.selectList(wrapper);
        if (messages.isEmpty()) {
            return List.of();
        }
        Map<String, List<MessageRecipient>> recipients = recipientService.findUnsentByMessages(messages.stream().map(Entity::getId).toList());
        List<MessageDispatchDTO> res = new ArrayList<>();
        for (Message message : messages) {
            recipients.getOrDefault(message.getId(), List.of()).forEach(x -> {
                MessageDispatchDTO dispatch = new MessageDispatchDTO();
                dispatch.setId(message.getId());
                dispatch.setTenantId(message.getTenantId());
                dispatch.setTitle(message.getTitle());
                dispatch.setContent(message.getContent());
                dispatch.setBusiness(message.getBusiness());
                dispatch.setUrl(message.getUrl());
                dispatch.setAttachments(message.getAttachments());
                dispatch.setRecipient(x);
                res.add(dispatch);
            });
        }
        return res;
    }

}
