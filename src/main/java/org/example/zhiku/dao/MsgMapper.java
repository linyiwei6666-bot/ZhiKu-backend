package org.example.zhiku.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.example.zhiku.entity.Message;

import java.util.List;
@Mapper
public interface MsgMapper extends BaseMapper<Message> {
    @Select("select * from message " +
            "where conversation_id = #{convId}")
    List<Message> selectByAndConvId(Long convId);
}
