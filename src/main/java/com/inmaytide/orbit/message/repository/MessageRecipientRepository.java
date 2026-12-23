package com.inmaytide.orbit.message.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.message.domain.MessageRecipient;
import org.apache.ibatis.annotations.Mapper;

/**
 * @author inmaytide
 * @since 2024/3/4
 */
@Mapper
public interface MessageRecipientRepository extends BaseMapper<MessageRecipient> {
}
