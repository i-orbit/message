package com.inmaytide.orbit.message.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.inmaytide.orbit.framework.core.domain.TombstoneEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import com.inmaytide.orbit.message.constants.ReadStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * @author inmaytide
 * @since 2024/2/27
 */
@Data
@Schema(title = "系统消息")
@EqualsAndHashCode(callSuper = true)
public class Message extends TombstoneEntity {

    @TableField(exist = false)
    private ReadStatus readStatus;

    private String tenantId;

    private String title;

    private String content;

    @TableField("business")
    private String messageType;

    private String source;

    private String businessType;

    private String businessId;

    private String url;

    @TableField(exist = false)
    private List<String> attachments;

}
