package com.inmaytide.orbit.message.service.impl;

import com.inmaytide.orbit.framework.core.domain.dto.TenantWelcome;
import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.message.configuration.ApplicationProperties;
import com.inmaytide.orbit.message.configuration.ErrorCode;
import com.inmaytide.orbit.message.constants.ReadStatus;
import com.inmaytide.orbit.message.constants.SendStatus;
import com.inmaytide.orbit.message.domain.Message;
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

class TenantWelcomeListenerTests {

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
        message.setBusiness("TENANT_WELCOME");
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

    /** Verifies replay safety and the initial routing and visibility of all three channels. */
    @Test
    void deliversOneWelcomePerTenant() {
        var mapper = new ObjectMapper();
        var repository = mock(MessageRepository.class);
        var recipients = mock(MessageRecipientRepository.class);
        var properties = new ApplicationProperties();
        var service = new MessageServiceImpl(repository, properties, new RecipientServiceImpl(properties, recipients));
        var listener = new TenantWelcomeListener(mapper, repository, service);
        var payload = mapper.writeValueAsString(new TenantWelcome("tenant", "user", "admin@example.org",
                "+12025550123", "Welcome", "Details"));
        when(repository.countProcessed("tenant")).thenReturn(0, 1);
        listener.consume(payload);
        listener.consume(payload);
        verify(repository).insert(any(Message.class));
        var captor = ArgumentCaptor.forClass(MessageRecipient.class);
        verify(recipients, times(3)).insert(captor.capture());
        var rows = captor.getAllValues();
        assertThat(rows).allMatch(r -> "user".equals(r.getRecipient()) && "tenant".equals(r.getMessageId()));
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
