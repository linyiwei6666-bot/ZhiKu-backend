-- 已有 ZhiKu_db 的增量脚本（2026-11-30，2026-12-03 按线上库核对并补齐）
-- 只补缺失表/索引/字段，并按需加宽已有列。按对象当前状态判断，可重复执行：
--   已存在的表/索引/列会跳过；varchar 只在长度小于目标时加宽；TEXT 只在尚未是 MEDIUMTEXT/LONGTEXT 时升级；
--   delete_status 只在缺少 DEFAULT 0 或仍可为空时修改。不会缩短字段、不会删数据。
--
-- 使用方式（本机 MySQL）：
--   mysql -uroot -p ZhiKu_db < zhiku-backend/src/main/resources/db/migration_20261130.sql

USE ZhiKu_db;

-- 兼容早期缺表：操作日志。线上已存在时此句是空操作。
CREATE TABLE IF NOT EXISTS operation_log (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT DEFAULT NULL,
  username VARCHAR(64) DEFAULT NULL,
  operation VARCHAR(64) DEFAULT NULL,
  request_method VARCHAR(16) DEFAULT NULL,
  request_url VARCHAR(255) DEFAULT NULL,
  method VARCHAR(255) DEFAULT NULL,
  request_param TEXT,
  result VARCHAR(32) DEFAULT NULL,
  error_message VARCHAR(1000) DEFAULT NULL,
  cost_time BIGINT DEFAULT NULL,
  ip VARCHAR(64) DEFAULT NULL,
  created_at DATETIME DEFAULT NULL,
  KEY idx_operation_log_user (user_id),
  KEY idx_operation_log_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

DROP PROCEDURE IF EXISTS zhiku_add_index_if_missing;
DROP PROCEDURE IF EXISTS zhiku_add_column_if_missing;
DROP PROCEDURE IF EXISTS zhiku_widen_varchar_if_needed;
DROP PROCEDURE IF EXISTS zhiku_promote_to_mediumtext_if_needed;
DROP PROCEDURE IF EXISTS zhiku_ensure_delete_status;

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

CREATE PROCEDURE zhiku_widen_varchar_if_needed(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_length INT,
    IN p_ddl TEXT
)
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND column_name = p_column
          AND data_type = 'varchar'
          AND character_maximum_length < p_length
    ) THEN
        SET @sql = p_ddl;
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$

CREATE PROCEDURE zhiku_promote_to_mediumtext_if_needed(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_ddl TEXT
)
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND column_name = p_column
          AND data_type IN ('tinytext', 'text')
    ) THEN
        SET @sql = p_ddl;
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$

CREATE PROCEDURE zhiku_ensure_delete_status(
    IN p_table VARCHAR(64)
)
BEGIN
    SET @upd = CONCAT('UPDATE `', p_table, '` SET delete_status = 0 WHERE delete_status IS NULL');
    PREPARE stmt FROM @upd;
    EXECUTE stmt;
    DEALLOCATE PREPARE stmt;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = p_table
          AND column_name = 'delete_status'
          AND (
                is_nullable = 'YES'
             OR column_default IS NULL
             OR column_default <> '0'
          )
    ) THEN
        SET @sql = CONCAT(
            'ALTER TABLE `', p_table,
            '` MODIFY COLUMN delete_status INT NOT NULL DEFAULT 0 COMMENT ''0=ACTIVE, 1=DELETING, 2=DELETED'''
        );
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
    'document_chunk',
    'idx_chunk_doc_id',
    'ALTER TABLE document_chunk ADD INDEX idx_chunk_doc_id (document_id)'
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
    'knowledge_base',
    'idx_kb_user_id',
    'ALTER TABLE knowledge_base ADD INDEX idx_kb_user_id (user_id)'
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
    'conversation',
    'idx_conv_user_id',
    'ALTER TABLE conversation ADD INDEX idx_conv_user_id (user_id)'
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
    'ALTER TABLE knowledge_base ADD COLUMN delete_status INT NOT NULL DEFAULT 0 COMMENT ''0=ACTIVE, 1=DELETING, 2=DELETED'''
);

CALL zhiku_add_column_if_missing(
    'conversation',
    'delete_status',
    'ALTER TABLE conversation ADD COLUMN delete_status INT NOT NULL DEFAULT 0 COMMENT ''0=ACTIVE, 1=DELETING, 2=DELETED'''
);

CALL zhiku_add_column_if_missing(
    'document',
    'error_message',
    'ALTER TABLE document ADD COLUMN error_message VARCHAR(1000) DEFAULT NULL'
);

-- 已有列按目标状态加宽/升级，已达标则跳过
CALL zhiku_widen_varchar_if_needed(
    'user',
    'email',
    128,
    'ALTER TABLE `user` MODIFY COLUMN email VARCHAR(128) NOT NULL'
);

CALL zhiku_widen_varchar_if_needed(
    'document',
    'oss_url',
    1024,
    'ALTER TABLE document MODIFY COLUMN oss_url VARCHAR(1024) NOT NULL COMMENT ''当前为本地绝对路径，后续可改为对象存储 key'''
);

CALL zhiku_widen_varchar_if_needed(
    'document',
    'error_message',
    1000,
    'ALTER TABLE document MODIFY COLUMN error_message VARCHAR(1000) DEFAULT NULL'
);

CALL zhiku_promote_to_mediumtext_if_needed(
    'document_chunk',
    'content',
    'ALTER TABLE document_chunk MODIFY COLUMN content MEDIUMTEXT NOT NULL'
);

CALL zhiku_promote_to_mediumtext_if_needed(
    'message',
    'content',
    'ALTER TABLE message MODIFY COLUMN content MEDIUMTEXT NOT NULL'
);

CALL zhiku_ensure_delete_status('knowledge_base');
CALL zhiku_ensure_delete_status('conversation');

DROP PROCEDURE IF EXISTS zhiku_add_index_if_missing;
DROP PROCEDURE IF EXISTS zhiku_add_column_if_missing;
DROP PROCEDURE IF EXISTS zhiku_widen_varchar_if_needed;
DROP PROCEDURE IF EXISTS zhiku_promote_to_mediumtext_if_needed;
DROP PROCEDURE IF EXISTS zhiku_ensure_delete_status;