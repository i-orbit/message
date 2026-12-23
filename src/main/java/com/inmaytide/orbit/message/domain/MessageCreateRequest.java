package com.inmaytide.orbit.message.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.springframework.beans.BeanUtils;

import java.util.List;

/**
 * @author inmaytide
 * @since 2024/2/29
 */
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class MessageCreateRequest extends Message {

    private List<MessageRecipient> recipients;

    public MessageCreateRequest(Message message, List<MessageRecipient> recipients) {
        BeanUtils.copyProperties(message, this);
        this.recipients = recipients;
    }

}
