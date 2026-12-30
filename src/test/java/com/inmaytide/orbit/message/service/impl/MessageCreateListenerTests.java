package com.inmaytide.orbit.message.service.impl;

import com.inmaytide.orbit.framework.core.domain.dto.MessageCreateEvent;
import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.message.configuration.ApplicationProperties;
import com.inmaytide.orbit.message.configuration.ErrorCode;
import com.inmaytide.orbit.message.constants.ReadStatus;
import com.inmaytide.orbit.message.constants.SendStatus;
import com.inmaytide.orbit.message.domain.Message;
import com.inmaytide.orbit.message.domain.MessageCreateRequest;
import com.inmaytide.orbit.message.service.MessageService;
import com.inmaytide.orbit.message.domain.MessageRecipient;
import com.inmaytide.orbit.message.repository.MessageRecipientRepository;
import com.inmaytide.orbit.message.repository.MessageRepository;
import com.inmaytide.orbit.message.domain.MessageDispatchDTO;
import com.inmaytide.orbit.message.service.RecipientService;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessagePreparator;

import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class MessageCreateListenerTests {

    /** Checks that the snapshot address is used without a user lookup or HTML interpretation. */
    @Test
    void preparesWelcomeMail() throws Exception {
        var mail = mock(JavaMailSender.class);
        var redis = mock(org.springframework.data.redis.core.StringRedisTemplate.class, RETURNS_DEEP_STUBS);
        String key = "orbit:welcome:tenant:user:admin@example.org";
        when(redis.opsForValue().get(key)).thenReturn(com.inmaytide.orbit.framework.core.utils.CodecUtils.encrypt("admin\nsecret<&>"));
        var sender = new MailMessageSender(redis, mail, null, mock(RecipientService.class), null, null);
        var message = new MessageDispatchDTO();
        var recipient = new MessageRecipient();
        message.setTenantId("tenant");
        message.setId("tenant");
        recipient.setRecipient("user");
        recipient.setDeliveryAddress("admin@example.org");
        message.setRecipient(recipient);
        message.setTitle("Welcome");
        message.setMessageType("TENANT_WELCOME");
        message.setContent("A & B。<test>");
        sender.send(java.util.List.of(message));
        var preparator = ArgumentCaptor.forClass(MimeMessagePreparator.class);
        verify(mail).send(preparator.capture());
        var mime = new MimeMessage((Session) null);
        preparator.getValue().prepare(mime);
        assertThat(mime.getAllRecipients()[0].toString()).isEqualTo("admin@example.org");
        assertThat(mime.getSubject()).isEqualTo("Welcome");
        var mixed = (Multipart) mime.getContent();
        var related = (Multipart) mixed.getBodyPart(0).getContent();
        var alternatives = (Multipart) related.getBodyPart(0).getContent();
        verify(redis).delete(key);
        assertThat(message.getContent()).isEqualTo("A & B。<test>");
        assertThat(alternatives.getBodyPart(0).getContent().toString()).contains("admin", "secret<&>");
        assertThat(alternatives.getBodyPart(1).getContent().toString())
                .contains("admin", "secret&lt;&amp;&gt;", "Welcome", "A &amp; B。</td>", "&lt;test&gt;", "width=\"100%\"")
                .doesNotContain("<test>");
    }

    /** Verifies independent system messages in the same tenant without external addresses. */
    @Test
    void createsIndependentInboxMessages() {
        var messages = mock(MessageService.class);
        var listener = new MessageCreateListener(new ObjectMapper(), mock(MessageRepository.class), messages);
        String payload = """
                {"id":"%s","tenantId":"tenant","business":"NOTICE","title":"Notice","content":"Details",
                 "recipients":[{"userId":"reader","sendMode":"SYSTEM"}]}
                """;
        listener.consume(payload.formatted("first"));
        listener.consume(payload.formatted("second"));
        var requests = ArgumentCaptor.forClass(MessageCreateRequest.class);
        verify(messages, times(2)).create(requests.capture());
        assertThat(requests.getAllValues()).extracting(Message::getId).containsExactly("first", "second");
        assertThat(requests.getValue().getMessageType()).isEqualTo("NOTICE");
        assertThat(requests.getValue().getRecipients().getFirst().getRecipient()).isEqualTo("reader");
        assertThat(requests.getValue().getRecipients()).singleElement()
                .extracting(MessageRecipient::getSendMode).isEqualTo(MessageSendMode.SYSTEM);
    }

    /** Rejects duplicate targets before writing any message or delivery rows. */
    @Test
    void rejectsDuplicateTargets() {
        var messages = mock(MessageService.class);
        var listener = new MessageCreateListener(new ObjectMapper(), mock(MessageRepository.class), messages);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> listener.consume("""
                {"id":"one","tenantId":"tenant","business":"NOTICE","title":"Notice","content":"Details",
                 "recipients":[{"userId":"reader","sendMode":"SYSTEM"},{"userId":"reader","sendMode":"SYSTEM"}]}
                """)).isInstanceOf(tools.jackson.core.JacksonException.class);
        verifyNoInteractions(messages);
    }

    /** Verifies replay safety and the initial routing and visibility of all three channels. */
    @Test
    void deliversEachMessageOnce() {
        var mapper = new ObjectMapper();
        var repository = mock(MessageRepository.class);
        var recipients = mock(MessageRecipientRepository.class);
        var properties = new ApplicationProperties();
        var service = new MessageServiceImpl(repository, properties, new RecipientServiceImpl(properties, recipients));
        var listener = new MessageCreateListener(mapper, repository, service);
        var payload = mapper.writeValueAsString(new MessageCreateEvent("event", "tenant", "ORDER_READY", "iam", "TENANT_ORDER", "order-1",
                "Ready", "Details", "/orders", java.util.List.of(
                new MessageCreateEvent.Recipient("user", MessageSendMode.SYSTEM, null),
                new MessageCreateEvent.Recipient("other", MessageSendMode.EMAIL, "admin@example.org"),
                new MessageCreateEvent.Recipient("user", MessageSendMode.SMS, "+12025550123"))));
        when(repository.countProcessed("event")).thenReturn(0, 1);
        listener.consume(payload);
        listener.consume(payload);
        var stored = ArgumentCaptor.forClass(Message.class);
        verify(repository).insert(stored.capture());
        assertThat(stored.getValue().getSource()).isEqualTo("iam");
        assertThat(stored.getValue().getBusinessType()).isEqualTo("TENANT_ORDER");
        assertThat(stored.getValue().getBusinessId()).isEqualTo("order-1");
        assertThat(stored.getValue().getMessageType()).isEqualTo("ORDER_READY");
        assertThat(stored.getValue().getTenantId()).isEqualTo("tenant");
        assertThat(stored.getValue().getUrl()).isEqualTo("/orders");
        var captor = ArgumentCaptor.forClass(MessageRecipient.class);
        verify(recipients, times(3)).insert(captor.capture());
        var rows = captor.getAllValues();
        assertThat(rows).allMatch(r -> "event".equals(r.getMessageId()));
        assertThat(rows).extracting(MessageRecipient::getRecipient).containsExactly("user", "other", "user");
        assertThat(rows).extracting(MessageRecipient::getSendMode)
                .containsExactly(MessageSendMode.SYSTEM, MessageSendMode.EMAIL, MessageSendMode.SMS);
        assertThat(rows).extracting(MessageRecipient::getSendStatus)
                .containsExactly(SendStatus.SENT, SendStatus.PENDING, SendStatus.PENDING);
        assertThat(rows.getFirst().getReadStatus()).isEqualTo(ReadStatus.UNREAD);
        assertThat(rows).extracting(MessageRecipient::getDeliveryAddress)
                .containsExactly(null, "admin@example.org", "+12025550123");

        var sms = rows.getLast();
        var dispatch = new MessageDispatchDTO();
        dispatch.setRecipient(sms);
        var delivery = mock(RecipientService.class);
        new MessageDispatchDelegator(java.util.List.of(), delivery).send(java.util.List.of(dispatch));
        verify(delivery).update(sms);
        assertThat(sms.getSendStatus()).isEqualTo(SendStatus.FAILURE);
        assertThat(sms.getFailureReason()).isEqualTo(ErrorCode.UNSUPPORTED_SEND_MODE.getDescription());
        assertThat(sms.getFailureCount()).isEqualByComparingTo("1");
        assertThat(rows.get(1).getSendStatus()).isEqualTo(SendStatus.PENDING);
        assertThat(rows.getFirst().getSendStatus()).isEqualTo(SendStatus.SENT);
    }
}
