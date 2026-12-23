package com.inmaytide.orbit.message.constants;

/**
 * @author inmaytide
 * @since 2026/12/22
 */
public enum SendStatus {

    PENDING,    // 待发送

    SENDING,    // 发送中

    SENT,       // 已发送

    FAILURE,     // 发送失败

    CANCELLED   // 已取消

}
