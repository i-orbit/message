package com.inmaytide.orbit.message.service;

import com.inmaytide.orbit.message.constants.ReadStatus;
import com.inmaytide.orbit.message.domain.MessageRecipient;

import java.util.List;
import java.util.Map;

/**
 * @author inmaytide
 * @since 2024/2/29
 */
public interface RecipientService {

    /** Returns the current user's system read states keyed by message ID. */
    Map<String, ReadStatus> inboxStates(List<String> ids);

    /** Returns the number of the current user's system deliveries changed to the requested state. */
    int markInbox(List<String> ids, ReadStatus status);

    void batchCreate(List<MessageRecipient> recipients);

    Map<String, List<MessageRecipient>> findByMessages(List<String> messageIds);

    Map<String, List<MessageRecipient>> findUnsentByMessages(List<String> messageIds);

    void update(MessageRecipient recipient);
}
