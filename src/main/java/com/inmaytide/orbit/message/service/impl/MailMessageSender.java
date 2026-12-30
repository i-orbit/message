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
import org.springframework.web.util.HtmlUtils;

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

    private final org.springframework.data.redis.core.StringRedisTemplate redis;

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
            String key = "TENANT_WELCOME".equals(message.getMessageType())
                    && targetEmail.equals(message.getRecipient().getDeliveryAddress())
                    && message.getTenantId() != null && message.getTenantId().equals(message.getId())
                    ? "orbit:welcome:" + message.getTenantId() + ":" + recipient + ":" + targetEmail : null;
            String encrypted = key == null ? null : redis.opsForValue().get(key);
            String content = message.getContent();
            if (encrypted != null) {
                String[] credentials = com.inmaytide.orbit.framework.core.utils.CodecUtils.decrypt(encrypted).split("\n", 2);
                content += "\n登录账号：" + credentials[0] + "\n初始密码：" + credentials[1]
                        + "\n首次登录时请设置新密码，请勿转发此邮件。";
            }
            mailSender.send(createMailMessage(message, targetEmail, content));
            if (encrypted != null) {
                try {
                    redis.delete(key);
                } catch (RuntimeException ignored) {
                    log.warn("Welcome credentials will expire automatically for message {}", message.getId());
                }
            }
            onSendSuccess(message.getRecipient());
        } catch (Exception e) {
            log.error("邮件消息{id = {}}发送失败, Cause by: ", message.getId(), e);
            onSendFailure(message.getRecipient(), ErrorCode.MESSAGE_DISPATCH_ERROR);
        }
    }

    /** Builds the MIME preparator for a message, recipient and email-only body. */
    private MimeMessagePreparator createMailMessage(MessageDispatchDTO message, String targetEmail, String content) {
        return m -> {
            MimeMessageHelper helper = new MimeMessageHelper(m, true, StandardCharsets.UTF_8.name());
            helper.setTo(targetEmail);
            if (message.getRecipient().getDeliveryAddress() != null) {
                if (StringUtils.isNotBlank(senderAddress)) {
                    helper.setFrom(senderAddress);
                }
                helper.setSubject(message.getTitle());
                if ("TENANT_WELCOME".equals(message.getMessageType())) {
                    helper.setText(content, welcomeHtml(message.getTitle(), content));
                } else {
                    helper.setText(message.getContent(), false);
                }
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

    /** Returns an HTML alternative for the plain-text welcome title and shared message body. */
    private static String welcomeHtml(String title, String content) {
        String[] lines = content.split("(?<=。)|\\R");
        StringBuilder rows = new StringBuilder();
        for (String line : lines) {
            if (line.isBlank()) {
                continue;
            }
            String style = rows.isEmpty()
                    ? "padding:0 0 20px;color:#243651;font-size:16px"
                    : "padding:14px 0;border-top:1px solid #e3eaf1;color:#374861;font-size:15px";
            rows.append("<tr><td style=\"line-height:1.75;overflow-wrap:anywhere;word-break:break-word;")
                    .append(style).append("\">").append(HtmlUtils.htmlEscape(line)).append("</td></tr>");
        }
        return """
                <!doctype html>
                <html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head>
                <body style="margin:0;background:#f1f5f9;font-family:Arial,'PingFang SC','Microsoft YaHei',sans-serif">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" bgcolor="#f1f5f9">
                  <tr><td align="center" style="padding:32px 12px">
                    <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" bgcolor="#ffffff"
                           style="max-width:580px;border-radius:16px">
                      <tr><td bgcolor="#142947" style="padding:28px 6%%;border-radius:16px 16px 0 0">
                        <div style="font-size:14px;font-weight:bold;letter-spacing:3px;color:#70e1d2">ORBIT</div>
                        <h1 style="margin:14px 0 0;color:#ffffff;font-size:24px;line-height:1.4;overflow-wrap:anywhere">%s</h1>
                      </td></tr>
                      <tr><td style="padding:26px 6%% 14px">
                        <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="table-layout:fixed">
                          %s
                        </table>
                      </td></tr>
                    </table>
                  </td></tr>
                </table>
                </body></html>
                """.formatted(HtmlUtils.htmlEscape(title), rows);
    }

}
