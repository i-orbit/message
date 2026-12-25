package com.inmaytide.orbit.message.controller;

import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.message.domain.Message;
import com.inmaytide.orbit.message.service.MessageService;
import com.inmaytide.orbit.message.domain.MessageCreateRequest;
import com.inmaytide.orbit.message.domain.MyMessagePagingQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import com.inmaytide.orbit.message.constants.ReadStatus;
import com.inmaytide.orbit.message.service.RecipientService;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * @author inmaytide
 * @since 2024/2/27
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "系统消息")
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageService service;

    private final RecipientService recipients;

    /** Identifies a bounded selection and the desired inbox state. */
    public record ReadRequest(@NotEmpty @Size(max = 100) List<@NotBlank @Size(max = 32) String> ids,
                              @NotNull ReadStatus status) {}

    /** Returns the current user's unread system message count. */
    @GetMapping("unread-count")
    public long unreadCount() {
        return service.unreadCount();
    }

    /** Returns the number of current-user deliveries changed by the selection. */
    @PutMapping("read-status")
    public AffectedResult mark(@Valid @RequestBody ReadRequest request) {
        return AffectedResult.of(recipients.markInbox(request.ids(), request.status()));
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
