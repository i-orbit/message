package com.inmaytide.orbit.message.service.impl;

import com.inmaytide.orbit.framework.core.domain.dto.MessageCreateEvent;
import com.inmaytide.orbit.message.domain.MessageCreateRequest;
import com.inmaytide.orbit.message.domain.MessageRecipient;
import com.inmaytide.orbit.message.repository.MessageRepository;
import com.inmaytide.orbit.message.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Creates one inbox message with independent delivery state per channel.
 */
@Component
@RequiredArgsConstructor
public class MessageCreateListener {

    private final ObjectMapper mapper;

    private final MessageRepository repository;

    private final MessageService messages;

    /**
     * Stores the serialized message once per globally unique message ID.
     */
    @KafkaListener(
            topics = MessageCreateEvent.TOPIC,
            groupId = "message-create",
            containerFactory = "messageCreateKafkaListenerContainerFactory",
            properties = "auto.offset.reset=earliest"
    )
    @Transactional
    public void consume(String payload) {
        MessageCreateEvent event = mapper.readValue(payload, MessageCreateEvent.class);
        if (event == null || repository.countProcessed(event.id()) > 0) {
            return;
        }
        MessageCreateRequest message = new MessageCreateRequest();
        message.setId(event.id());
        message.setTenantId(event.tenantId());
        message.setTitle(event.title());
        message.setContent(event.content());
        message.setMessageType(event.messageType());
        message.setSource(event.source());
        message.setBusinessType(event.businessType());
        message.setBusinessId(event.businessId());
        message.setUrl(event.url());
        message.setRecipients(event.recipients().stream().map(MessageCreateListener::recipient).toList());
        messages.create(message);
    }

    /**
     * Maps a delivery target to a new recipient without accepting producer-supplied delivery state.
     */
    private static MessageRecipient recipient(MessageCreateEvent.Recipient target) {
        MessageRecipient recipient = new MessageRecipient();
        recipient.setRecipient(target.recipient());
        recipient.setSendMode(target.sendMode());
        recipient.setDeliveryAddress(target.deliveryAddress());
        return recipient;
    }
}
