package com.inmaytide.orbit.message.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.framework.security.configuration.SecurityErrorCode;
import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.message.configuration.ApplicationProperties;
import com.inmaytide.orbit.message.configuration.ErrorCode;
import com.inmaytide.orbit.message.constants.ReadStatus;
import com.inmaytide.orbit.message.constants.SendStatus;
import com.inmaytide.orbit.message.domain.MessageRecipient;
import com.inmaytide.orbit.message.repository.MessageRecipientRepository;
import com.inmaytide.orbit.message.service.RecipientService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author inmaytide
 * @since 2024/2/29
 */
@Service
@RequiredArgsConstructor
public class RecipientServiceImpl implements RecipientService {

    private final ApplicationProperties properties;

    private final MessageRecipientRepository repository;

    /** Returns the authenticated inbox owner or rejects anonymous access. */
    private static String owner() {
        return SecurityUtils.getCurrentAuthenticatedUserId()
                .orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
    }

    @Override
    public Map<String, ReadStatus> inboxStates(List<String> ids) {
        if (ids.isEmpty()) return Map.of();
        var query = new LambdaQueryWrapper<MessageRecipient>()
                .select(MessageRecipient::getMessageId, MessageRecipient::getReadStatus)
                .eq(MessageRecipient::getRecipient, owner())
                .eq(MessageRecipient::getSendMode, MessageSendMode.SYSTEM)
                .in(MessageRecipient::getMessageId, ids);
        return repository.selectList(query).stream().collect(Collectors.toMap(
                MessageRecipient::getMessageId, MessageRecipient::getReadStatus,
                (a, b) -> a == ReadStatus.UNREAD ? a : b));
    }

    @Override
    public int markInbox(List<String> ids, ReadStatus status) {
        if (ids.isEmpty()) return 0;
        var update = new LambdaUpdateWrapper<MessageRecipient>()
                .eq(MessageRecipient::getRecipient, owner())
                .eq(MessageRecipient::getSendMode, MessageSendMode.SYSTEM)
                .in(MessageRecipient::getMessageId, ids)
                .ne(MessageRecipient::getReadStatus, status)
                .set(MessageRecipient::getReadStatus, status)
                .set(MessageRecipient::getReadStatusTime, Instant.now());
        SecurityUtils.getCurrentTenantId().ifPresentOrElse(
                tenant -> update.apply("message_id IN (SELECT id FROM message WHERE deleted = 0 AND tenant_id = {0})", tenant),
                () -> update.apply("message_id IN (SELECT id FROM message WHERE deleted = 0)"));
        return repository.update(null, update);
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public void batchCreate(List<MessageRecipient> recipients) {
        if (CollectionUtils.isEmpty(recipients) || recipients.stream().anyMatch(e -> e.getMessageId() == null || e.getRecipient() == null || e.getSendMode() == null)) {
            throw new ProblemDetailsException(ErrorCode.MESSAGE_RECIPIENTS_NOT_EMPTY);
        }
        recipients.forEach(e -> {
            e.setSendStatus(SendStatus.PENDING);
            e.setSendStatusTime(Instant.now());
            e.setReadStatus(ReadStatus.UNREAD);
            e.setReadStatusTime(Instant.now());
            // 系统内部消息不需要定时程序调用第三方接口发送，直接置为发送成功
            if (e.getSendMode() == MessageSendMode.SYSTEM) {
                e.setSendStatus(SendStatus.SENT);
            }
            // 邮箱消息和短信消息无法获取到已读回执，默认视为已读
            if (e.getSendMode() == MessageSendMode.EMAIL || e.getSendMode() == MessageSendMode.SMS) {
                e.setReadStatus(ReadStatus.READ);
            }
            repository.insert(e);
        });
    }

    @Override
    public Map<String, List<MessageRecipient>> findByMessages(List<String> messageIds) {
        if (CollectionUtils.isEmpty(messageIds)) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<MessageRecipient> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(MessageRecipient::getMessageId, messageIds);
        return repository.selectList(wrapper).stream().collect(Collectors.groupingBy(MessageRecipient::getMessageId, Collectors.toList()));
    }

    @Override
    public Map<String, List<MessageRecipient>> findUnsentByMessages(List<String> messageIds) {
        if (CollectionUtils.isEmpty(messageIds)) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<MessageRecipient> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(MessageRecipient::getMessageId, messageIds);
        wrapper.and(w -> {
            w.eq(MessageRecipient::getSendStatus, SendStatus.PENDING)
                    .or(ww -> {
                        ww.eq(MessageRecipient::getSendStatus, SendStatus.FAILURE);
                        ww.lt(MessageRecipient::getFailureCount, properties.getMaximumNumberOfExternalMessageResends());
                    });
        });
        return repository.selectList(wrapper).stream().collect(Collectors.groupingBy(MessageRecipient::getMessageId, Collectors.toList()));
    }

    @Override
    public void update(MessageRecipient recipient) {
        repository.updateById(recipient);
    }

}
