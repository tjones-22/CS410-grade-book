# Gradebook command TODOs

## New commands to implement

The checked commands are implemented. The unchecked commands appear in help but
still return "not implemented yet". Completing a pending command requires its
query/business logic, argument validation, output, and shell handler.
Update its help text and add JUnit 5 tests when it is implemented.

- [ ] `show-categories` — list the selected class's categories, configured
  weights, and rescaled percentages.
  **Already available:** `CategoryRepository.list()` returns names and weights
  for the category display inside `show-class`.
  **Still needed:** extend/add a query that rescales weights to percentages in
  SQL; add a standalone shell handler that accepts no arguments, requires an
  active class, and formats the result. Test percentages and class scoping.

- [ ] `show-assignments` — list assignments grouped by category, including
  descriptions, maximum points, and each category's total possible points.
  **Already available:** `AssignmentRepository.list()` returns assignment
  details for `show-class`, currently ordered by assignment name.
  **Still needed:** group/order by category, calculate category possible-point
  subtotals in SQL, and define the display for empty categories. Add the
  no-argument, class-scoped shell handler and formatted output. Test grouping,
  subtotals, empty categories, and isolation between classes.

- [x] `show-students [<string>]` — implemented end to end. The shell accepts zero
  or one search argument, requires `activeClass()`, and calls
  `StudentRepository.listStudents(search, key, ConsoleOutput::rows)`.
  Empty search lists all students enrolled in the active class; a search matches
  names/usernames case-insensitively. Help and JUnit tests cover class scoping,
  quoted names, empty/no-match/literal searches, missing selection, and extra
  arguments. `show-class` retains its existing enrollment roster query.

- [ ] `grade <assignment> <username> <points>` — insert or replace a grade.
  **Already available:** the `Grades` table and its D7 foreign keys; no Java
  grade-writing repository/service method exists yet.
  **Still needed:** implement grade lookup/upsert and a three-argument,
  class-scoped handler. Require an assignment and student enrollment in that
  exact class. Reject negative points; allow extra credit with a warning showing
  the assignment maximum. Preserve D7 and make multi-statement work atomic.
  Confirm successful writes. Test new/replacement grades, zero scores, extra
  credit, negative input, unknown assignments, and unenrolled students in JUnit 5.

- [x] `student-grades <username>` — implemented end to end through
  `GradeReportRepository.studentGrades()` and one packaged SQL query. Includes
  assignments, ungraded markers, category subtotals/weights, and both overall
  figures. SQL views implement independent total/attempted denominators, empty
  and unattempted category exclusion, real zero attempts, and no-grade handling.
  Java rounds only for display. JUnit covers the exact 45.45/85.00 example,
  fractional precision, empty categories/classes, extra credit, validation,
  result cleanup, and the single-query requirement.

- [x] `gradebook` — implemented end to end through
  `GradeReportRepository.gradebook()` and one packaged SQL query. Includes every
  enrolled student, including no-grade students, with both figures and stable
  last-name ordering. New/updated identities retain an explicit `lastName`;
  rows with NULL surnames fall back to their final name token. JUnit
  verifies multiword surnames, ordering, class scoping, empty rosters, single-query
  execution, and agreement with `student-grades`.

The application expects the current `schema.sql`, including `Students.lastName`,
`category_scores`, and `student_scores`. After schema edits, run `./reset-db.sh`
to delete this project's Docker data volume and initialize a fresh database.
This erases existing records; there are no schema-upgrade scripts.

Validation: all 58 JUnit 5 tests passed. Run `./test.sh` to reproduce the checks
against a disposable Docker database. Grade entry (`grade`) is still pending;
report fixtures insert grades directly for testing.
