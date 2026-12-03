-- 智库完整建表脚本（MySQL 8）
-- 新环境执行本文件即可得到与当前实体一致的表结构。
-- 已有库请改用同目录下的 migration_20261130.sql，按需补索引，不要直接在生产库全量重建。

CREATE DATABASE IF NOT EXISTS ZhiKu_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE ZhiKu_db;

CREATE TABLE IF NOT EXISTS `user` (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(64) NOT NULL,
  password VARCHAR(255) NOT NULL,
  email VARCHAR(128) DEFAULT NULL,
  created_at DATETIME DEFAULT NULL,
  updated_at DATETIME DEFAULT NULL,
  UNIQUE KEY uk_user_username (username),
  UNIQUE KEY uk_user_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS knowledge_base (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  name VARCHAR(64) NOT NULL,
  description VARCHAR(255) DEFAULT NULL,
  delete_status INT NOT NULL DEFAULT 0 COMMENT '0=ACTIVE, 1=DELETING, 2=DELETED',
  created_at DATETIME DEFAULT NULL,
  updated_at DATETIME DEFAULT NULL,
  KEY idx_kb_user_status (user_id, delete_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS document (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  knowledge_base_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  file_name VARCHAR(255) DEFAULT NULL,
  file_type VARCHAR(32) DEFAULT NULL,
  file_size BIGINT DEFAULT NULL,
  oss_url VARCHAR(1024) DEFAULT NULL COMMENT '当前为本地绝对路径，后续可改为对象存储 key',
  status VARCHAR(32) NOT NULL COMMENT 'PENDING/PARSING/EMBEDDING/COMPLETED/FAILED/DELETING/DELETED',
  chunk_count INT DEFAULT NULL,
  error_message VARCHAR(512) DEFAULT NULL,
  created_at DATETIME DEFAULT NULL,
  updated_at DATETIME DEFAULT NULL,
  KEY idx_document_kb (knowledge_base_id),
  KEY idx_document_user (user_id),
  KEY idx_document_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS document_chunk (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  document_id BIGINT NOT NULL,
  chunk_index INT NOT NULL,
  content MEDIUMTEXT,
  vector_id VARCHAR(64) DEFAULT NULL,
  created_at DATETIME DEFAULT NULL,
  UNIQUE KEY uk_document_chunk_doc_index (document_id, chunk_index),
  KEY idx_document_chunk_vector (vector_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS conversation (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  knowledge_base_id BIGINT NOT NULL,
  title VARCHAR(128) DEFAULT NULL,
  delete_status INT NOT NULL DEFAULT 0 COMMENT '0=ACTIVE, 1=DELETING, 2=DELETED',
  created_at DATETIME DEFAULT NULL,
  updated_at DATETIME DEFAULT NULL,
  KEY idx_conv_user_status (user_id, delete_status),
  KEY idx_conv_kb (knowledge_base_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS message (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  conversation_id BIGINT NOT NULL,
  role VARCHAR(32) NOT NULL,
  content MEDIUMTEXT,
  reference_chunks JSON DEFAULT NULL,
  prompt_tokens INT DEFAULT NULL,
  completion_tokens INT DEFAULT NULL,
  created_at DATETIME DEFAULT NULL,
  KEY idx_message_conv (conversation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS outbox_event (
  event_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  event_type VARCHAR(64) NOT NULL,
  business_id BIGINT DEFAULT NULL,
  publish_status VARCHAR(32) NOT NULL COMMENT 'PENDING/SENT/FAILED',
  publish_retry_count INT NOT NULL DEFAULT 0,
  payload TEXT,
  next_retry_at DATETIME DEFAULT NULL,
  created_at DATETIME DEFAULT NULL,
  updated_at DATETIME DEFAULT NULL,
  KEY idx_outbox_publish_retry (publish_status, next_retry_at),
  KEY idx_outbox_business (business_id, event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS aip_usage_log (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT DEFAULT NULL,
  model_name VARCHAR(128) DEFAULT NULL,
  prompt_tokens INT DEFAULT NULL,
  completion_tokens INT DEFAULT NULL,
  cost DECIMAL(18, 6) DEFAULT NULL,
  created_at DATETIME DEFAULT NULL,
  KEY idx_aip_usage_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
