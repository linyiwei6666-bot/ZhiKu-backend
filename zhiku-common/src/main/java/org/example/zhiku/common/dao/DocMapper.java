package org.example.zhiku.common.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.example.zhiku.common.entity.Document;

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

    // 解析流程更新状态（PARSING / EMBEDDING）：文档已被删除时不覆盖 DELETING / DELETED，返回 0
    @Update("update document set status = #{status}, updated_at = #{updatedAt} " +
            "where id = #{id} and status not in ('DELETING', 'DELETED')")
    int updateStatusIfNotDeleting(@Param("id") Long id,
                                  @Param("status") String status,
                                  @Param("updatedAt") LocalDateTime updatedAt);

    // 进入 EMBEDDING 并记录切片总数：同样不覆盖 DELETING / DELETED
    @Update("update document set status = #{status}, chunk_count = #{chunkCount}, updated_at = #{updatedAt} " +
            "where id = #{id} and status not in ('DELETING', 'DELETED')")
    int updateEmbeddingIfNotDeleting(@Param("id") Long id,
                                     @Param("status") String status,
                                     @Param("chunkCount") Integer chunkCount,
                                     @Param("updatedAt") LocalDateTime updatedAt);

    // 只把仍在处理中的文档标为 FAILED：不覆盖 DELETING / DELETED / COMPLETED / 已有 FAILED
    @Update("update document set status = #{status}, error_message = #{errorMessage}, updated_at = #{updatedAt} " +
            "where id = #{id} and status in ('PENDING', 'PARSING', 'EMBEDDING')")
    int markFailedIfProcessing(@Param("id") Long id,
                               @Param("status") String status,
                               @Param("errorMessage") String errorMessage,
                               @Param("updatedAt") LocalDateTime updatedAt);
}