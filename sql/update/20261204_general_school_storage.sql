-- General uses the existing School entity (IndexProp 22), including cross-server serialization.
-- Run with the intended game database selected, before installing the new server JARs.
-- Idempotent: add on a legacy database, widen an earlier TEXT installation, no player-data reset.
SET @general_column_type = (SELECT DATA_TYPE FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'plant_soldier_school'
      AND COLUMN_NAME = 'generalSerialized' LIMIT 1);
SET @general_storage_sql = CASE
    WHEN @general_column_type IS NULL THEN
      'ALTER TABLE plant_soldier_school ADD COLUMN generalSerialized MEDIUMTEXT NULL'
    WHEN @general_column_type = 'text' THEN
      'ALTER TABLE plant_soldier_school MODIFY COLUMN generalSerialized MEDIUMTEXT NULL'
    ELSE 'SELECT ''generalSerialized already exists; verify MEDIUMTEXT or LONGTEXT'' AS migration_result'
END;
PREPARE general_storage_stmt FROM @general_storage_sql;
EXECUTE general_storage_stmt;
DEALLOCATE PREPARE general_storage_stmt;
