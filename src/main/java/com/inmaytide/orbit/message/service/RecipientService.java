package com.inmaytide.orbit.message.service;

import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.message.domain.MessageRecipient;

import java.util.List;
import java.util.Map;

/**
 * @author inmaytide
 * @since 2024/2/29
 */
public interface RecipientService {

    void batchCreate(List<MessageRecipient> recipients);

    Map<String, List<MessageRecipient>> findByMessages(List<String> messageIds);

    Map<String, List<MessageRecipient>> findUnsentByMessages(List<String> messageIds);

    void update(MessageRecipient recipient);
}
