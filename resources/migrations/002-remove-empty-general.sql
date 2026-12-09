-- Remove the former automatic placeholder only when it has no assignments.
-- Preserve populated General categories and any configured with a different weight.
USE university;
DELETE c FROM Categories c
WHERE c.name = 'General' AND c.weight = 100
  AND NOT EXISTS (
      SELECT 1 FROM Assignments a
      WHERE a.courseNumber = c.courseNumber AND a.sectionNumber = c.sectionNumber
        AND a.term = c.term AND a.categoryName = c.name
  );
