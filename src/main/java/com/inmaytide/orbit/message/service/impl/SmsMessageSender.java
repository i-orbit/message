package com.inmaytide.orbit.message.service.impl;

import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.message.configuration.ErrorCode;
import com.inmaytide.orbit.message.domain.MessageDispatchDTO;
import com.inmaytide.orbit.message.service.MessageSender;
import com.inmaytide.orbit.message.service.RecipientService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * @author inmaytide
 * @since 2024/3/8
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SmsMessageSender implements MessageSender {

    private final RecipientService recipientService;

    @Override
    public boolean support(MessageSendMode sendMode) {
        return sendMode == MessageSendMode.SMS;
    }

    @Override
    public RecipientService getRecipientService() {
        return recipientService;
    }

    @Override
    public void send(MessageDispatchDTO message) {
        onSendFailure(message.getRecipient(), ErrorCode.UNSUPPORTED_SEND_MODE);
    }

}
