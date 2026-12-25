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

    /** Returns the current inbox's unread message count across all dates. */
    long unreadCount();

    void create(MessageCreateRequest message);

    /**
     * 查询指定消息发送类型的需要发送的消息列表
     */
    List<MessageDispatchDTO> findDispatchableMessages();

    PageResult<Message> pagination(MyMessagePagingQuery query);

}
