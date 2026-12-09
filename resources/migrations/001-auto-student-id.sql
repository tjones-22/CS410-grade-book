-- Preserve existing student IDs, enrollments, and grades while enabling generated IDs.
USE university;
-- MySQL requires this session-local setting when altering a referenced column.
-- The column's type and existing values stay unchanged; all foreign keys remain defined.
SET @previous_foreign_key_checks = @@FOREIGN_KEY_CHECKS;
SET FOREIGN_KEY_CHECKS = 0;
ALTER TABLE Students MODIFY COLUMN studentID INT NOT NULL AUTO_INCREMENT;
SET FOREIGN_KEY_CHECKS = @previous_foreign_key_checks;
