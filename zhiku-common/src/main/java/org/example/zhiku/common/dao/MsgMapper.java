package org.example.zhiku.common.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.example.zhiku.common.entity.Message;

import java.util.List;
@Mapper
public interface MsgMapper extends BaseMapper<Message> {
    @Select("select * from message " +
            "where conversation_id = #{convId} " +
            "order by id asc")
    List<Message> selectByAndConvId(Long convId);

    @Delete("delete from message where conversation_id = #{convId};")
    Integer delByConvId(Long convId);
}
