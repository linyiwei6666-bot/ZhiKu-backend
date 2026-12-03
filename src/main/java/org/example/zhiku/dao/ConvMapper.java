package org.example.zhiku.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.zhiku.entity.Conversation;

import java.util.List;

@Mapper
public interface ConvMapper extends BaseMapper<Conversation> {
    @Select("select * from conversation where user_id = #{userId} and id = #{id} and delete_status = 0")
    Conversation selectByUserIdAndId(Long userId, Long id);
    @Select("select * from conversation where user_id = #{userId} and delete_status = 0")
    List<Conversation> selectByUserId(Long userId);
    @Select("select * from conversation where knowledge_base_id = #{kBaseId} and delete_status = 0")
    List<Conversation> selectBykBaseId(Long kBaseId);
    @Select("select * from conversation where knowledge_base_id = #{kBaseId}")
    List<Conversation> selectBykBaseIdNotStatus(Long kBaseId);
}
