-- 智库完整建表脚本（MySQL 8）
-- 按 2026-12-03 本机 ZhiKu_db 现状整理，已与线上库对齐（含字段加宽、MEDIUMTEXT、delete_status 默认值、用量日志表名 api_usage_log）。
-- 与线上库仍刻意保留的差异（不影响当前业务，未改库）：
--   1. user.username 脚本 varchar(64)，线上 varchar(50)；接口校验上限 32，当前互不影响。
--   2. document.file_type/status、message.role 脚本略宽于线上（线上多为 varchar(20)）。
-- 已有库请改用同目录下的 migration_20261130.sql，按需补齐，不要直接在生产库全量重建。

CREATE DATABASE IF NOT EXISTS ZhiKu_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE ZhiKu_db;

CREATE TABLE IF NOT EXISTS `user` (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(64) NOT NULL,
  password VARCHAR(255) NOT NULL,
  email VARCHAR(128) NOT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_username (username),
  UNIQUE KEY uk_user_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS knowledge_base (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(500) DEFAULT NULL,
  delete_status INT NOT NULL DEFAULT 0 COMMENT '0=ACTIVE, 1=DELETING, 2=DELETED',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_kb_user_id (user_id),
  KEY idx_kb_user_status (user_id, delete_status),
  CONSTRAINT fk_kb_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS document (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  knowledge_base_id BIGINT UNSIGNED NOT NULL,
  user_id BIGINT UNSIGNED NOT NULL,
  file_name VARCHAR(255) NOT NULL,
  file_type VARCHAR(32) NOT NULL COMMENT 'pdf/docx/txt/md',
  file_size BIGINT UNSIGNED NOT NULL COMMENT '字节',
  oss_url VARCHAR(1024) NOT NULL COMMENT '当前为本地绝对路径，后续可改为对象存储 key',
  status VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PARSING/EMBEDDING/COMPLETED/FAILED/DELETING/DELETED',
  chunk_count INT UNSIGNED NOT NULL DEFAULT 0,
  error_message VARCHAR(1000) DEFAULT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_document_kb (knowledge_base_id),
  KEY idx_document_user (user_id),
  KEY idx_document_status (status),
  CONSTRAINT fk_doc_kb FOREIGN KEY (knowledge_base_id) REFERENCES knowledge_base (id) ON DELETE CASCADE,
  CONSTRAINT fk_doc_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS document_chunk (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  document_id BIGINT UNSIGNED NOT NULL,
  chunk_index INT UNSIGNED NOT NULL COMMENT '分区顺序，从0开始',
  content MEDIUMTEXT NOT NULL,
  vector_id VARCHAR(100) DEFAULT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_document_chunk_doc_index (document_id, chunk_index),
  KEY idx_chunk_doc_id (document_id),
  KEY idx_document_chunk_vector (vector_id),
  CONSTRAINT fk_chunk_doc FOREIGN KEY (document_id) REFERENCES document (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS conversation (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  knowledge_base_id BIGINT UNSIGNED NOT NULL,
  title VARCHAR(200) DEFAULT NULL,
  delete_status INT NOT NULL DEFAULT 0 COMMENT '0=ACTIVE, 1=DELETING, 2=DELETED',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_conv_user_id (user_id),
  KEY idx_conv_user_status (user_id, delete_status),
  KEY idx_conv_kb (knowledge_base_id),
  CONSTRAINT fk_conv_kb FOREIGN KEY (knowledge_base_id) REFERENCES knowledge_base (id) ON DELETE CASCADE,
  CONSTRAINT fk_conv_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS message (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT UNSIGNED NOT NULL,
  role VARCHAR(32) NOT NULL COMMENT 'user/assistant',
  content MEDIUMTEXT NOT NULL,
  reference_chunks JSON DEFAULT NULL COMMENT '引用的chunk_id列表，用于溯源',
  prompt_tokens INT UNSIGNED DEFAULT 0 COMMENT '输入消耗的token',
  completion_tokens INT UNSIGNED DEFAULT 0 COMMENT '输出消耗的token',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_message_conv (conversation_id),
  CONSTRAINT fk_msg_conv FOREIGN KEY (conversation_id) REFERENCES conversation (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS outbox_event (
  event_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  event_type VARCHAR(255) NOT NULL,
  business_id BIGINT NOT NULL,
  publish_status VARCHAR(255) NOT NULL COMMENT 'PENDING/SENT/FAILED',
  publish_retry_count INT NOT NULL DEFAULT 0,
  payload TEXT,
  next_retry_at DATETIME DEFAULT NULL,
  created_at DATETIME DEFAULT NULL,
  updated_at DATETIME DEFAULT NULL,
  KEY idx_outbox_publish_retry (publish_status, next_retry_at),
  KEY idx_outbox_business (business_id, event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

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

-- 与实体 ApiUsageLog 的 @TableName 一致，使用线上已有表名 api_usage_log，不再创建 aip_usage_log。
CREATE TABLE IF NOT EXISTS api_usage_log (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT UNSIGNED NOT NULL,
  model_name VARCHAR(50) NOT NULL,
  prompt_tokens INT UNSIGNED DEFAULT 0,
  completion_tokens INT UNSIGNED DEFAULT 0,
  cost DECIMAL(10, 6) DEFAULT 0.000000,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_log_user_id (user_id),
  KEY idx_log_created_at (created_at),
  CONSTRAINT fk_log_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;