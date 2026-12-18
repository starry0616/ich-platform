-- ============================================================================
-- 增量迁移脚本（仅用于历史 MySQL 库按需升级；当前运行库已具备该列时无需重复执行）
-- 目的：为 cms_article 补充 favorite_count 字段，与 sql/00_schema.sql、schema-h2.sql
--      及 InteractionService.changeCounter() 保持一致。
-- 执行方式：先只读检查 information_schema.COLUMNS，确认缺失后再由 DBA/运维手动执行。
-- ============================================================================

SET @col_exists := (
  SELECT COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'cms_article'
    AND COLUMN_NAME = 'favorite_count'
);

SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `cms_article` ADD COLUMN `favorite_count` INT NOT NULL DEFAULT 0 AFTER `view_count`',
  'SELECT ''cms_article.favorite_count already exists, skipped'' AS info'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;