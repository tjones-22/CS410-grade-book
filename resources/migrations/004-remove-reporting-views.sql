-- Remove the withdrawn D8 reporting implementation; preserve every table and record.
USE university;
DROP VIEW IF EXISTS student_grade_report;
DROP VIEW IF EXISTS student_scores;
DROP VIEW IF EXISTS category_scores;
