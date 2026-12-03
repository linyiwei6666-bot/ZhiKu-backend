-- 已有 ZhiKu_db 的增量脚本（2026-11-30）
-- 只补缺失索引/字段，可重复执行。不要在未备份的生产库上直接跑破坏性语句。
-- 本脚本不会删表、改列类型或清空数据。
--
-- 使用方式（本机 MySQL）：
--   mysql -uroot -p ZhiKu_db < src/main/resources/db/migration_20261130.sql

USE ZhiKu_db;

DROP PROCEDURE IF EXISTS zhiku_add_index_if_missing;
DROP PROCEDURE IF EXISTS zhiku_add_column_if_missing;

DELIMITER $$

CREATE PROCEDURE zhiku_add_index_if_missing(
    IN p_table VARCHAR(64),
    IN p_index VARCHAR(64),
    IN p_ddl TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND index_name = p_index
    ) THEN
        SET @sql = p_ddl;
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$

CREATE PROCEDURE zhiku_add_column_if_missing(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_ddl TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND column_name = p_column
    ) THEN
        SET @sql = p_ddl;
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$

DELIMITER ;

-- 若已有重复 (document_id, chunk_index) 数据，先手工清理后再加唯一索引
CALL zhiku_add_index_if_missing(
    'document_chunk',
    'uk_document_chunk_doc_index',
    'ALTER TABLE document_chunk ADD UNIQUE INDEX uk_document_chunk_doc_index (document_id, chunk_index)'
);

CALL zhiku_add_index_if_missing(
    'document_chunk',
    'idx_document_chunk_vector',
    'ALTER TABLE document_chunk ADD INDEX idx_document_chunk_vector (vector_id)'
);

CALL zhiku_add_index_if_missing(
    'user',
    'uk_user_username',
    'ALTER TABLE user ADD UNIQUE INDEX uk_user_username (username)'
);

CALL zhiku_add_index_if_missing(
    'user',
    'uk_user_email',
    'ALTER TABLE user ADD UNIQUE INDEX uk_user_email (email)'
);

CALL zhiku_add_index_if_missing(
    'outbox_event',
    'idx_outbox_publish_retry',
    'ALTER TABLE outbox_event ADD INDEX idx_outbox_publish_retry (publish_status, next_retry_at)'
);

CALL zhiku_add_index_if_missing(
    'outbox_event',
    'idx_outbox_business',
    'ALTER TABLE outbox_event ADD INDEX idx_outbox_business (business_id, event_type)'
);

CALL zhiku_add_index_if_missing(
    'knowledge_base',
    'idx_kb_user_status',
    'ALTER TABLE knowledge_base ADD INDEX idx_kb_user_status (user_id, delete_status)'
);

CALL zhiku_add_index_if_missing(
    'document',
    'idx_document_kb',
    'ALTER TABLE document ADD INDEX idx_document_kb (knowledge_base_id)'
);

CALL zhiku_add_index_if_missing(
    'document',
    'idx_document_user',
    'ALTER TABLE document ADD INDEX idx_document_user (user_id)'
);

CALL zhiku_add_index_if_missing(
    'document',
    'idx_document_status',
    'ALTER TABLE document ADD INDEX idx_document_status (status)'
);

CALL zhiku_add_index_if_missing(
    'conversation',
    'idx_conv_user_status',
    'ALTER TABLE conversation ADD INDEX idx_conv_user_status (user_id, delete_status)'
);

CALL zhiku_add_index_if_missing(
    'conversation',
    'idx_conv_kb',
    'ALTER TABLE conversation ADD INDEX idx_conv_kb (knowledge_base_id)'
);

CALL zhiku_add_index_if_missing(
    'message',
    'idx_message_conv',
    'ALTER TABLE message ADD INDEX idx_message_conv (conversation_id)'
);

-- 兼容早期库缺列的情况；已有列会跳过
CALL zhiku_add_column_if_missing(
    'knowledge_base',
    'delete_status',
    'ALTER TABLE knowledge_base ADD COLUMN delete_status INT NOT NULL DEFAULT 0'
);

CALL zhiku_add_column_if_missing(
    'conversation',
    'delete_status',
    'ALTER TABLE conversation ADD COLUMN delete_status INT NOT NULL DEFAULT 0'
);

CALL zhiku_add_column_if_missing(
    'document',
    'error_message',
    'ALTER TABLE document ADD COLUMN error_message VARCHAR(512) DEFAULT NULL'
);

DROP PROCEDURE IF EXISTS zhiku_add_index_if_missing;
DROP PROCEDURE IF EXISTS zhiku_add_column_if_missing;
