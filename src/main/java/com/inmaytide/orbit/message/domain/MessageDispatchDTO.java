package com.inmaytide.orbit.message.domain;

import lombok.Data;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/12/23
 */
@Data
public class MessageDispatchDTO {

    private String id;

    private String tenantId;

    private String title;

    private String content;

    private String messageType;

    private String url;

    private List<String> attachments;

    private MessageRecipient recipient;

    private String targetEmail;

}
