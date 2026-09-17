package org.example.zhiku.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import lombok.Data;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.example.zhiku.entity.Document;

import java.util.List;

@Mapper
public interface DocMapper extends BaseMapper<Document> {
    @Select("select * from document where knowledge_base_id = #{kBaseId} and user_id = #{userId}")
    List<Document> selectByKBaseIdAndUserId(Long kBaseId, Long userId);

    @Select("select * from document where id = #{id} and user_id = #{userId} limit 1")
    Document selectByIdAndUserId(Long id, Long userId);

    @Select("select count(*) from document_chunk where document_id = #{documentId}")
    long countChunks(Long documentId);

    @Delete("delete from document where knowledge_base_id = #{keyBaseId}")
    Integer delBykBaseId(Long keyBaseId);
}
