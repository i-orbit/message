package com.inmaytide.orbit.message.service.impl;

import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.message.configuration.ErrorCode;
import com.inmaytide.orbit.message.domain.MessageDispatchDTO;
import com.inmaytide.orbit.message.service.MessageSender;
import com.inmaytide.orbit.message.service.RecipientService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @author inmaytide
 * @since 2026/12/24
 */
@Slf4j
@Getter
@Service
@RequiredArgsConstructor
public class MessageDispatchDelegator implements MessageSender {

    private final List<MessageSender> senders;

    private final RecipientService recipientService;

    @Override
    public boolean support(MessageSendMode sendingMode) {
        return false;
    }

    @Override
    public void send(MessageDispatchDTO message) {
        if (message == null) {
            log.warn("Skipping message dispatch: message is null");
            return;
        }
        if (message.getRecipient() == null || StringUtils.isBlank(message.getRecipient().getRecipient()) || message.getRecipient().getSendMode() == null) {
            log.warn("Skipping message dispatch: recipient is missing");
            return;
        }
        getMessageSender(message.getRecipient().getSendMode()).ifPresentOrElse(
                sender -> sender.send(message),
                () -> this.onSendFailure(message.getRecipient(), ErrorCode.UNSUPPORTED_SEND_MODE)
        );
    }

    @Override
    public void send(List<MessageDispatchDTO> messages) {
        if (messages == null || messages.isEmpty()) {
            log.warn("No messages available for dispatch");
            return;
        }
        Map<Boolean, List<MessageDispatchDTO>> partitioned = messages.stream().collect(Collectors.partitioningBy(this::isDispatchable));
        List<MessageDispatchDTO> unavailableMessages = partitioned.get(false);
        List<MessageDispatchDTO> availableMessages = partitioned.get(true);
        if (!unavailableMessages.isEmpty()) {
            log.warn("Skipping {} invalid messages out of {}: missing message, recipient or send mode", unavailableMessages.size(), messages.size());
        }
        availableMessages.stream()
                .collect(Collectors.groupingBy(e -> e.getRecipient().getSendMode()))
                .forEach((sendMode, grouped) -> {
                    getMessageSender(sendMode).ifPresentOrElse(
                            sender -> sender.send(grouped),
                            () -> grouped.forEach(e -> this.onSendFailure(e.getRecipient(), ErrorCode.UNSUPPORTED_SEND_MODE))
                    );
                });
    }

    private boolean isDispatchable(MessageDispatchDTO message) {
        return message != null
                && message.getRecipient() != null
                && StringUtils.isNotBlank(message.getRecipient().getRecipient())
                && message.getRecipient().getSendMode() != null;
    }

    private Optional<MessageSender> getMessageSender(MessageSendMode sendMode) {
        return senders.stream().filter(e -> e.support(sendMode)).findFirst();
    }
}
