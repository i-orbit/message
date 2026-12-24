package com.inmaytide.orbit.message.service.impl;

import com.inmaytide.orbit.framework.clients.module.core.api.FileCenter;
import com.inmaytide.orbit.framework.clients.module.core.api.SystemPropertyService;
import com.inmaytide.orbit.framework.clients.module.core.dto.FileMeta;
import com.inmaytide.orbit.framework.clients.module.iam.api.UserService;
import com.inmaytide.orbit.framework.core.constants.SystemPropertyKeys;
import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.message.configuration.ErrorCode;
import com.inmaytide.orbit.message.domain.AttachmentDataSource;
import com.inmaytide.orbit.message.domain.MessageDispatchDTO;
import com.inmaytide.orbit.message.domain.MessageRecipient;
import com.inmaytide.orbit.message.service.MessageSender;
import com.inmaytide.orbit.message.service.RecipientService;
import jakarta.activation.DataHandler;
import jakarta.activation.DataSource;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.MimeUtility;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.mail.javamail.MimeMessagePreparator;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * @author inmaytide
 * @since 2024/3/4
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MailMessageSender implements MessageSender {

    @Value("${spring.mail.username:}")
    private String senderAddress;

    private final JavaMailSender mailSender;

    private final UserService userService;

    private final RecipientService recipientService;

    private final SystemPropertyService propertyService;

    private final FileCenter fileCenter;

    @Override
    public boolean support(MessageSendMode sendingMode) {
        return sendingMode == MessageSendMode.EMAIL;
    }

    @Override
    public RecipientService getRecipientService() {
        return recipientService;
    }


    @Override
    public void send(List<MessageDispatchDTO> messages) {
        if (CollectionUtils.isEmpty(messages)) {
            log.warn("No messages available for dispatch.");
            return;
        }
        messages.stream().filter(m -> StringUtils.isNotBlank(m.getRecipient().getDeliveryAddress()))
                .forEach(this::send);
        messages = messages.stream().filter(m -> StringUtils.isBlank(m.getRecipient().getDeliveryAddress())).toList();
        if (messages.isEmpty()) {
            return;
        }
        List<String> recipients = messages.stream().map(MessageDispatchDTO::getRecipient).filter(Objects::nonNull).map(MessageRecipient::getRecipient).filter(StringUtils::isNotBlank).toList();
        Map<String, String> userEmails = userService.findEmailsByIds(recipients);
        messages.stream().peek(e -> e.setTargetEmail(userEmails.get(e.getRecipient().getRecipient()))).forEach(this::send);
    }

    @Override
    public void send(MessageDispatchDTO message) {
        Objects.requireNonNull(message);
        Objects.requireNonNull(message.getRecipient());
        String recipient = message.getRecipient().getRecipient();
        String targetEmail = StringUtils.defaultIfBlank(message.getRecipient().getDeliveryAddress(), message.getTargetEmail());
        if (StringUtils.isBlank(targetEmail)) {
            targetEmail = userService.findEmailsByIds(List.of(recipient)).get(recipient);
        }
        if (StringUtils.isBlank(targetEmail)) {
            onSendFailure(message.getRecipient(), ErrorCode.MESSAGE_RECIPIENT_EMAIL_NOT_CONFIGURED);
            return;
        }
        try {
            mailSender.send(createMailMessage(message, targetEmail));
            onSendSuccess(message.getRecipient());
        } catch (Exception e) {
            log.error("邮件消息{id = {}}发送失败, Cause by: ", message.getId(), e);
            onSendFailure(message.getRecipient(), ErrorCode.MESSAGE_DISPATCH_ERROR);
        }
    }

    private MimeMessagePreparator createMailMessage(MessageDispatchDTO message, String targetEmail) {
        return m -> {
            MimeMessageHelper helper = new MimeMessageHelper(m, true, StandardCharsets.UTF_8.name());
            helper.setTo(targetEmail);
            if (message.getRecipient().getDeliveryAddress() != null) {
                if (StringUtils.isNotBlank(senderAddress)) {
                    helper.setFrom(senderAddress);
                }
                helper.setSubject(message.getTitle());
                helper.setText(message.getContent(), false);
                return;
            }
            helper.setSubject(propertyService.getValue(message.getTenantId(), SystemPropertyKeys.SYSTEM_SHOW_NAME).orElse(StringUtils.EMPTY) + "-" + message.getTitle());
            MimeMultipart multipart = new MimeMultipart("related");
            MimeBodyPart body = new MimeBodyPart();
            body.setContent(message.getContent(), "text/html;charset=utf-8");
            multipart.addBodyPart(body);

            if (CollectionUtils.isNotEmpty(message.getAttachments())) {
                Map<String, FileMeta> fileMetas = fileCenter.listFileMetas(new HashSet<>(message.getAttachments())).stream().collect(Collectors.toMap(FileMeta::getId, Function.identity()));
                for (String fileId : message.getAttachments()) {
                    FileMeta fileMeta = fileMetas.get(fileId);
                    if (fileMeta == null) {
                        throw new IllegalStateException("Attachment file metadata not found: fileId=" + fileId);
                    }
                    MimeBodyPart attachPart = new MimeBodyPart();
                    DataSource dataSource = new AttachmentDataSource(fileMeta.getOriginalName(), MediaType.APPLICATION_OCTET_STREAM_VALUE, () -> fileCenter.getFileContent(fileId));
                    attachPart.setDataHandler(new DataHandler(dataSource));
                    attachPart.setFileName(MimeUtility.encodeText(fileMeta.getOriginalName(), StandardCharsets.UTF_8.name(), null));
                    multipart.addBodyPart(attachPart);
                }
            }
            m.setContent(multipart);
        };
    }

}
