package com.inmaytide.orbit.message.service;

import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.message.domain.Message;
import com.inmaytide.orbit.message.domain.MessageCreateRequest;
import com.inmaytide.orbit.message.domain.MessageDispatchDTO;
import com.inmaytide.orbit.message.domain.MyMessagePagingQuery;

import java.util.List;

/**
 * @author inmaytide
 * @since 2024/2/28
 */
public interface MessageService {

    String RESOURCE_TYPE = "Message";
    
    long unreadCount();

    void create(MessageCreateRequest message);

    List<MessageDispatchDTO> findDispatchableMessages();

    PageResult<Message> pagination(MyMessagePagingQuery query);

}
