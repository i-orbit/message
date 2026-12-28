package com.inmaytide.orbit.message.configuration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import com.inmaytide.orbit.framework.core.exception.ErrorCodeDescriptor;

/**
 * @author inmaytide
 * @since 2023/5/6
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode implements ErrorCodeDescriptor {

    MESSAGE_RECIPIENTS_NOT_EMPTY(HttpStatus.BAD_REQUEST, "message_recipients_not_empty", "消息接收列表不能为空"),

    MESSAGE_RECIPIENT_EMAIL_NOT_CONFIGURED(HttpStatus.BAD_REQUEST, "message_recipient_email_not_configured", "消息接收人未配置有效邮箱地址"),

    MESSAGE_DISPATCH_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "message_dispatch_error", "消息发送失败, 请联系管理员查看详细日志信息"),

    UNSUPPORTED_SEND_MODE(HttpStatus.BAD_REQUEST, "unsupported_send_mode", "未支持的消息发送模式")
    ;

    private final HttpStatus httpStatus;

    private final String code;

    private final String description;


}
