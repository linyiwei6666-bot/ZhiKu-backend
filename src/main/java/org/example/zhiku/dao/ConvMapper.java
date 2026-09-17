package org.example.zhiku.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.example.zhiku.entity.Conversation;

import java.util.List;

@Mapper
public interface ConvMapper extends BaseMapper<Conversation> {
    @Select("select * from conversation where user_id = #{userId} and id = #{id}")
    Conversation selectByUserIdAndId(Long userId, Long id);
    @Select("select * from conversation where user_id = #{userId}")
    List<Conversation> selectByUserId(Long userId);
}
