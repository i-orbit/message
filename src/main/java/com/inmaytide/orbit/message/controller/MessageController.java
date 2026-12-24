package com.inmaytide.orbit.message.controller;

import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.message.domain.Message;
import com.inmaytide.orbit.message.service.MessageService;
import com.inmaytide.orbit.message.domain.MessageCreateRequest;
import com.inmaytide.orbit.message.domain.MyMessagePagingQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

/**
 * @author inmaytide
 * @since 2024/2/27
 */
@RestController
@Tag(name = "系统消息")
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageService service;

    public MessageController(MessageService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "创建消息")
    public void create(MessageCreateRequest message) {
        // Only trusted internal events can supply an external delivery address.
        if (message.getRecipients() != null) {
            message.getRecipients().forEach(recipient -> recipient.setDeliveryAddress(null));
        }
        service.create(message);
    }

    @GetMapping
    @Operation(summary = "分页查询我的系统消息")
    public PageResult<Message> pagination(@ModelAttribute MyMessagePagingQuery query) {
        return service.pagination(query);
    }

}
