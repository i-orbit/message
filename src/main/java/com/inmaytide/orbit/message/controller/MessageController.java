package com.inmaytide.orbit.message.controller;

import com.inmaytide.orbit.message.MessageBusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.message.domain.Message;
import com.inmaytide.orbit.message.service.MessageService;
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

    /**
     * Identifies a bounded selection and the desired inbox state.
     */
    public record ReadRequest(@NotEmpty @Size(max = 100) List<@NotBlank @Size(max = 32) String> ids,
                              @NotNull ReadStatus status) {
    }

    /**
     * Returns the current user's unread system message count.
     */
    @GetMapping("unread-count")
    public long unreadCount() {
        return service.unreadCount();
    }

    /**
     * Returns the number of current-user deliveries changed by the selection.
     */
    @PutMapping("read-status")
    @Operation(summary = "批量修改指定消息阅读状态")
    @OperationLog(operationType = OperationType.UPDATE, businessType = MessageBusinessType.Codes.MESSAGE)
    public AffectedResult updateReadStatus(@Valid @RequestBody ReadRequest request) {
        return AffectedResult.of(recipients.markInbox(request.ids(), request.status()));
    }

    @GetMapping
    @Operation(summary = "分页查询我的系统消息")
    @OperationLog(operationType = OperationType.QUERY, businessType = MessageBusinessType.Codes.MESSAGE)
    public PageResult<Message> pagination(@ModelAttribute MyMessagePagingQuery query) {
        return service.pagination(query);
    }

}
