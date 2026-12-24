package com.inmaytide.orbit.message.domain;

import com.inmaytide.orbit.framework.core.domain.Entity;
import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.message.constants.ReadStatus;
import com.inmaytide.orbit.message.constants.SendStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * @author inmaytide
 * @since 2024/2/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MessageRecipient extends Entity {

    private String messageId;

    private String recipient;

    private String deliveryAddress;

    private MessageSendMode sendMode;

    private SendStatus sendStatus;

    private Instant sendStatusTime;

    private ReadStatus readStatus;

    private Instant readStatusTime;

    private BigDecimal failureCount;

    private String failureReason;

    public BigDecimal getFailureCount() {
        if (failureCount == null) {
            failureCount = BigDecimal.ZERO;
        }
        return failureCount;
    }
}
