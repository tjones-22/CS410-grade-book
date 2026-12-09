# Implementation status

## Implemented

- Class creation, listing, selection, and details.
- Category creation, configured weights, and configured percentages.
- Assignment creation and category-grouped listings with possible-point totals.
- Standalone student creation with generated IDs.
- Student creation/reuse and enrollment through both `add-student` forms.
- Class roster listing and case-insensitive student searches.
- Grade insertion/replacement, zero scores, and extra-credit warnings.
- D7 composite foreign-key enforcement and transactional grade entry.
- Help, quit/exit, terminal input editing, and basic validation.

## Not implemented

- `student-grades <username>`: retained in the shell/help but returns "not implemented yet".
- `gradebook`: retained in the shell/help but returns "not implemented yet".
- D8/§4 reporting, total and attempted grade calculations, category exclusion
  for those calculations, and report output. Reporting SQL, views, Java table
  code, and report-specific tests have been removed.

The remaining 52 JUnit tests cover implemented behavior and the pending-command
messages. Run `./test.sh` with Docker Desktop running. The sample dump retains
its classes, students, assignments, enrollments, and recorded grades.
