package org.example.zhiku.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.zhiku.entity.Document;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface DocMapper extends BaseMapper<Document> {
    @Select("select * from document where knowledge_base_id = #{kBaseId} and user_id = #{userId}")
    List<Document> selectByKBaseIdAndUserId(Long kBaseId, Long userId);

    @Select("select * from document where knowledge_base_id = #{kBaseId}")
    List<Document> selectByKBaseId(Long kBaseId);

    @Select("select * from document where id = #{id} and user_id = #{userId} limit 1")
    Document selectByIdAndUserId(Long id, Long userId);

    @Select("select count(*) from document_chunk where document_id = #{documentId}")
    long countChunks(Long documentId);

    @Update("update document set status = #{status}, updated_at = #{updatedAt} " +
            "where id = #{id} and user_id = #{userId} and status not in ('DELETING', 'DELETED')")
    int markDeletingIfActive(@Param("id") Long id,
                             @Param("userId") Long userId,
                             @Param("status") String status,
                             @Param("updatedAt") LocalDateTime updatedAt);
}
