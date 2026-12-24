package com.inmaytide.orbit.message.service.impl;

import com.inmaytide.orbit.framework.core.domain.dto.TenantWelcome;
import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.message.domain.MessageCreateRequest;
import com.inmaytide.orbit.message.domain.MessageRecipient;
import com.inmaytide.orbit.message.repository.MessageRepository;
import com.inmaytide.orbit.message.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/** Creates one inbox message with independent delivery state per channel. */
@Component
@RequiredArgsConstructor
public class TenantWelcomeListener {

    private final ObjectMapper mapper;
    private final MessageRepository repository;
    private final MessageService messages;

    /** Stores the serialized registration once, using the tenant ID as the welcome message key. */
    @KafkaListener(topics = TenantWelcome.TOPIC, groupId = "message-tenant-welcome",
            containerFactory = "tenantWelcomeKafkaListenerContainerFactory",
            properties = "auto.offset.reset=earliest")
    @Transactional
    public void consume(String payload) {
        TenantWelcome event = mapper.readValue(payload, TenantWelcome.class);
        if (repository.countProcessed(event.tenantId()) > 0) {
            return;
        }
        MessageCreateRequest message = new MessageCreateRequest();
        message.setId(event.tenantId());
        message.setTenantId(event.tenantId());
        message.setTitle(event.title());
        message.setContent(event.content());
        message.setBusiness("TENANT_WELCOME");
        message.setRecipients(List.of(
                recipient(event.administratorId(), MessageSendMode.SYSTEM, null),
                recipient(event.administratorId(), MessageSendMode.EMAIL, event.email()),
                recipient(event.administratorId(), MessageSendMode.SMS, event.phone())));
        messages.create(message);
    }

    /** Returns a recipient for the administrator, channel and optional external address. */
    private static MessageRecipient recipient(String userId, MessageSendMode mode, String address) {
        MessageRecipient recipient = new MessageRecipient();
        recipient.setRecipient(userId);
        recipient.setSendMode(mode);
        recipient.setDeliveryAddress(address);
        return recipient;
    }
}
