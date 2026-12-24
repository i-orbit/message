package com.inmaytide.orbit.message.service;

import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.message.configuration.ErrorCode;
import com.inmaytide.orbit.message.constants.SendStatus;
import com.inmaytide.orbit.message.domain.MessageDispatchDTO;
import com.inmaytide.orbit.message.domain.MessageRecipient;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;


/**
 * 消息发送至第三方(SMS、EMAIL等)发送器接口
 *
 * @author inmaytide
 * @since 2024/3/4
 */
public interface MessageSender {

    boolean support(MessageSendMode sendingMode);

    default void send(List<MessageDispatchDTO> messages) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        messages.forEach(this::send);
    }

    void send(MessageDispatchDTO message);

    RecipientService getRecipientService();

    default void onSendSuccess(MessageRecipient recipient) {
        recipient.setSendStatus(SendStatus.SENT);
        recipient.setSendStatusTime(Instant.now());
        getRecipientService().update(recipient);
    }

    default void onSendFailure(MessageRecipient recipient, ErrorCode errorCode) {
        recipient.setSendStatus(SendStatus.FAILURE);
        recipient.setSendStatusTime(Instant.now());
        recipient.setFailureCount(recipient.getFailureCount().add(BigDecimal.ONE));
        recipient.setFailureReason(errorCode.getDescription());
        getRecipientService().update(recipient);
    }

}
