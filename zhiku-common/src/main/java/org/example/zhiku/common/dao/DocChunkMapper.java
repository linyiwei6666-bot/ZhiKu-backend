package org.example.zhiku.common.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.example.zhiku.common.entity.DocumentChunk;

@Mapper
public interface DocChunkMapper extends BaseMapper<DocumentChunk> {
    @Select("select * from document_chunk where document_id = #{documentId} and chunk_index = #{chunkIndex} limit 1")
    DocumentChunk selectByDocumentIdAndChunkIndex(Long documentId, Integer chunkIndex);
    @Delete("delete from document_chunk where document_id = #{documentId}")
    Integer delByDocId(Long documentId);
    @Select("select * from document_chunk where vector_id = #{vectorId}")
    DocumentChunk selectByVectorId(String vectorId);
}
