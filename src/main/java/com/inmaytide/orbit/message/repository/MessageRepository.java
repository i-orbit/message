package com.inmaytide.orbit.message.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.message.domain.Message;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * @author inmaytide
 * @since 2024/2/29
 */
@Mapper
public interface MessageRepository extends BaseMapper<Message> {

    /** Returns whether the event ID was processed, including soft-deleted messages. */
    @Select("SELECT COUNT(*) FROM message WHERE id = #{id}")
    int countProcessed(String id);
}
