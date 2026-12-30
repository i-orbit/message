package com.inmaytide.orbit.message.domain;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.core.utils.MoreStrings;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.framework.security.configuration.SecurityErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * @author inmaytide
 * @since 2024/3/13
 */
@Data
@Schema(title = "我的消息分页查询")
@EqualsAndHashCode(callSuper = true)
public class MyMessagePagingQuery extends PageQuery {

    @Schema(title = "按创建时间查询-时间范围开始时间")
    private Instant start;

    @Schema(title = "按创建时间查询-时间范围结束时间")
    private Instant end;

    /** Exclusive upper bound for calendar ranges, independent of timestamp precision. */
    private Instant before;

    @Schema(title = "消息业务类型", description = "业务编码, 多个逗号隔开")
    private String businesses;

    private String messageTypes;
    private String businessType;
    private String businessId;
    private String source;

    @Schema(title = "阅读状态")
    private String readingStatuses;

    /** Returns the requested filter values as individual query parameters. */
    private List<String> businessList() {
        String types = StringUtils.defaultIfBlank(messageTypes, businesses);
        if (StringUtils.isBlank(types)) {
            return Collections.emptyList();
        }
        return MoreStrings.splitByCommas(types);
    }


    /** Returns the requested filter values as individual query parameters. */
    private List<String> readingStatusList() {
        if (StringUtils.isBlank(readingStatuses)) {
            return Collections.emptyList();
        }
        return MoreStrings.splitByCommas(readingStatuses);
    }

    public LambdaQueryWrapper<Message> toWrapper() {
        LambdaQueryWrapper<Message> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(StringUtils.isNotBlank(getKeywords()), w -> w.like(Message::getTitle, getKeywords()).or().like(Message::getContent, getKeywords()));
        wrapper.ge(getStart() != null, Message::getCreatedAt, getStart());
        wrapper.lt(before != null, Message::getCreatedAt, before);
        wrapper.le(getEnd() != null, Message::getCreatedAt, getEnd());
        wrapper.eq(StringUtils.isNotBlank(businessType), Message::getBusinessType, businessType);
        wrapper.eq(StringUtils.isNotBlank(businessId), Message::getBusinessId, businessId);
        wrapper.eq(StringUtils.isNotBlank(source), Message::getSource, source);
        wrapper.in(CollectionUtils.isNotEmpty(businessList()), Message::getMessageType, businessList());
        SecurityUtils.getCurrentTenantId().ifPresent(id -> wrapper.eq(Message::getTenantId, id));
        addSubQuery(wrapper);
        return wrapper;
    }

    private void addSubQuery(LambdaQueryWrapper<Message> wrapper) {
        String subSQL = "id in (select message_id from message_recipient where send_mode = {0} and recipient = {1} %s)";
        List<Object> values = new ArrayList<>();
        values.add(MessageSendMode.SYSTEM.name());
        values.add(SecurityUtils.getCurrentAuthenticatedUserId().orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED)));
        String condition = "";
        if (CollectionUtils.isNotEmpty(readingStatusList())) {
            String params = IntStream.range(2, readingStatusList().size() + 2).mapToObj("{%d}"::formatted).collect(Collectors.joining(","));
            condition = "and read_status in (%s)".formatted(params);
            values.addAll(readingStatusList());
        }
        wrapper.apply(subSQL.formatted(condition), values.toArray());
    }

}
