SELECT s.username, s.studentID, s.name, r.total_grade, r.attempted_grade
FROM student_scores r JOIN Students s USING (studentID)
WHERE r.courseNumber = ? AND r.sectionNumber = ? AND r.term = ?
ORDER BY COALESCE(NULLIF(s.lastName, ''), SUBSTRING_INDEX(TRIM(s.name), ' ', -1)),
         s.name, s.username, s.studentID
