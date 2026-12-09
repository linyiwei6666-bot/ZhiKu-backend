package org.example.zhiku.common.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.zhiku.common.entity.OutboxEvent;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OutboxMapper extends BaseMapper<OutboxEvent> {
    @Select("select * from outbox_event " +
            "where publish_status = 'PENDING' and next_retry_at <= #{time} " +
            "order by event_id asc limit #{limit} for update skip locked")
    List<OutboxEvent> selectByPubStatusAndTime(@Param("time") LocalDateTime time, @Param("limit") int limit);
}
