package org.example.zhiku.common.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.example.zhiku.common.entity.KnowledgeBase;

import java.util.List;

@Mapper
public interface KBaseMapper extends BaseMapper<KnowledgeBase> {
    @Select("select * from knowledge_base where name = #{name} and user_id = #{userId} and delete_status = 0 limit 1 ")
    KnowledgeBase selectByNameAndUserId(String name, Long userId);

    @Select("select * from knowledge_base where user_id = #{userId} and delete_status = 0")
    List<KnowledgeBase> selectByUserId(Long userId);

    @Select("select * from knowledge_base where id = #{id} and user_id = #{userId} and delete_status = 0 limit 1")
    KnowledgeBase selectByIdAndUserId(Long id, Long userId);

    @Select("select * from knowledge_base where id = #{id} and user_id = #{userId} limit 1")
    KnowledgeBase selectByIdAndUserIdIncludeDeleting(Long id, Long userId);
}
