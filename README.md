# CS410 Gradebook

A Java 21 command-line gradebook backed by MySQL. Classes are identified by
course, section, and term; students can enroll in multiple classes. Individual scores can be recorded and replaced. D8 grade reports are not implemented.

## Team members and contributions

Contributions below are summarized from the repository's commit history.

| Team member | Contributions |
| --- | --- |
| Tristan Jones | Initial database connection and schema work; command loop and class/student workflows; table/service organization; earlier reporting work (removed from the current implementation); build, test, and database-reset scripts; sample database dump; JLine shell integration. |
| Westley Foster | Category and assignment listing commands; grade-entry table/service/shell implementation; Javadoc documentation. |

## Setup, build, and run

### 1. Requirements

- JDK **21 or later**, with `java`, `javac`, and `jar` on `PATH`. The build targets Java 21.
- Docker Desktop running, with Docker Compose v2 (`docker compose`).
- MySQL **8.4**, supplied by the `mysql:8.4` image in `docker-compose.yml`. The sample dump was generated with MySQL **8.4.13**.
- A POSIX shell on macOS/Linux, or Git Bash/WSL on Windows. The commands below use POSIX shell syntax.

Run all commands from the repository root, containing `build.sh` and
`docker-compose.yml`. Application dependencies are already vendored in `lib/`:
MySQL Connector/J 26.10.0, dotenv-java 3.2.0, and JLine 3.30.17 (`jdk8` artifact,
compatible with Java 21). No Maven or Gradle installation is required. Docker
may need Internet access to download its MySQL image on first use.

### 2. Configure credentials

For a fresh checkout, copy the example configuration:

```sh
cp .env.example .env
```

Set `.env` to the following complete local development configuration. These
example passwords can be replaced with your own nonempty values before startup:

```dotenv
MYSQL_ROOT_PASSWORD='local-root-change-me'
DB_USER=gradebook
DB_PASSWORD='local-gradebook-change-me'
MYSQL_PORT=3307
DB_URL="jdbc:mysql://127.0.0.1:${MYSQL_PORT}/university?allowPublicKeyRetrieval=true&useSSL=false"
```

Compose creates `university` and the `gradebook` application account. The Java
application reads `.env` directly; no `source` or `export` command is necessary.
Keep passwords single-quoted without embedded single quotes or trailing
backslashes. `.env` is ignored by Git. Existing environment variables override
file values; unset old `DB_URL`, `DB_USER`, `DB_PASSWORD`, or `MYSQL_PORT` exports
if they point elsewhere. Java expands only `${MYSQL_PORT}` in `DB_URL`.

The database binds to `127.0.0.1:3307`, avoiding a native MySQL server on port
3306. If 3307 is occupied, change `MYSQL_PORT`; the example JDBC URL follows it.
Changing passwords in `.env` does not update accounts already stored in an
existing MySQL volume. Use the reset procedure below for a fresh database.

### 3. Start MySQL and load the schema

```sh
docker compose config --quiet
docker compose up -d --wait --wait-timeout 180 mysql
```

On an empty data volume, Compose automatically loads **`resources/schema.sql`**
(the project's `schema.sql`) through `/docker-entrypoint-initdb.d/01-schema.sql`.
It creates all six tables and indexes. The health check
waits for the application account and `Grades` table to be available. Do not
import the schema a second time into the populated database: its table creation
statements do not drop existing tables.

To recreate this project's database from the current schema:

```sh
./reset-db.sh
```

**Reset deletes every record in this project's Docker database volume.** It
loads the schema only; import the sample dump afterward if desired. Normal
startup/restart preserves existing data and does not rerun the schema.

For a manual schema import into an otherwise empty MySQL 8.4 server, the SQL
file is self-contained and selects `university`:

```sh
mysql --user=root --password < resources/schema.sql
```

The remaining instructions use the Compose-created server and accounts.

### 4. Load the sample database dump

With the Compose database running:

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' < dump.sql
```

**Import replaces the existing gradebook tables and data in
`university`.** The dump includes schema and data, so it can also initialize an
empty server without first importing `resources/schema.sql`. It contains no
accounts or passwords. For a separate MySQL server, load it with
`mysql --user=root --password < dump.sql`.

The fictional sample data contains **12 students, 27 enrollments, 17 assignments,
and 135 grades**, covering three classes in two terms:

| Course | Section | Term | Description |
| --- | --- | --- | --- |
| CS410 | 1 | Fa26 | Databases, including relational design, SQL, transactions, and the gradebook project. |
| CS310 | 1 | Fa26 | Data Structures and Algorithms. |
| CS350 | 1 | Sp26 | Software Engineering. |

CS410 includes partially graded work for `jbrooks`, no recorded grades for
`hdavis`, and a recorded zero for `nwilliams`. Its Final category contains a
100-point exam with no attempts by anyone; Participation has no assignments (an explicitly configured sample category). The sample data remains available, but the reporting commands do not calculate
or display total or attempted grades.

The submitted `dump.sql` was produced directly by `mysqldump` and verified by
restoring it into an empty disposable MySQL database. To regenerate it from the
running database, following the [MySQL mysqldump documentation](https://dev.mysql.com/doc/refman/9.7/en/mysqldump.html):

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -uroot --single-transaction --no-tablespaces --set-gtid-purged=OFF --databases university' > dump.sql
```

`--single-transaction` takes a consistent InnoDB snapshot, `--databases` includes
database selection/creation, and the other options omit tablespace and GTID
replication state. Regeneration exports the database's current contents.

### 5. Build and run

```sh
./build.sh
java -jar build/gradebook.jar
```

Keep `lib/` beside `build/`: the executable JAR references these vendored
libraries. Build output and compiled classes are ignored by Git. Schema and migration
resources are packaged into the JAR. Rebuild after changing Java or bundled SQL.

For a quick grading walkthrough with the sample database, enter:

```text
list-classes
select-class CS410 Fa26 1
show-class
show-categories
show-assignments
gradebook
student-grades jbrooks
student-grades hdavis
help grade
quit
```

Interactive terminals use JLine for the class-aware prompt, highlighting,
completion, and in-session history. Tab completes commands and command names
after `help`; Up/Down recalls input. `NO_COLOR=1` disables colors. Piped input
uses the plain-text command loop. Quit with `quit`, `exit`, or end-of-input.

### 6. Run the tests

```sh
./test.sh
```

With Docker Desktop running and `.env` configured, this builds the application,
compiles the JUnit 5.11.4 suites, and runs **52 tests** against a separate,
temporary MySQL container. It removes that container and volume on success or
failure. Reports go to `build/test-reports/`; failures return a nonzero exit
status. The normal development database is unchanged.

Integration tests also run directly from the editor with Docker Desktop running
and the project root as working directory. `TestDatabase` creates a separate
Compose project with generated credentials and an available port, shares it for
the JUnit run, and cleans it up afterward. This direct mode needs no `.env` or
manual environment variables. Startup logs go to `build/cs410-editor-*.log`.
When the script supplies `DB_TEST_URL`, it must match `DB_URL`; the extension
reuses that explicitly selected disposable database.

`.project`, `.classpath`, and `.settings/` describe the Java 21 project to
Eclipse/JDT language servers. Application classes compile to `build/eclipse/main`
and tests to `build/eclipse/test`. Import/open the project root; clean/reload the
Java language server workspace if old unresolved-class diagnostics remain.

## Create students before enrolling them

`create-student <username> <last> <first>` creates a student without requiring a
selected class or enrolling them. MySQL assigns the student ID and the shell
prints it. Duplicate usernames are rejected without renaming the existing
student. Names containing spaces can be quoted.

```text
create-student jdoe Doe Jane
create-student asmith Smith Alex
select-class CS410 Fa26 1
add-student jdoe
add-student asmith
```

Both original `add-student` forms keep their existing behavior, including the
explicit-ID form. A student created without enrollment cannot receive grades
until enrolled; D7 is unchanged.

`Students.studentID` now uses `AUTO_INCREMENT`. Existing installations can apply
the following one-time migration instead of resetting/importing the database;
it preserves all existing IDs, students, enrollments, and grades:

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' < resources/migrations/001-auto-student-id.sql
```

Fresh schema initialization and the updated sample dump already include this
change. Rebuild with `./build.sh` before running the new command.

## Commands

Enter one complete command per line. Double-quote arguments containing spaces;
inside arguments, `\"` represents a literal quote and `\\` a literal backslash.
Class-scoped commands require a selected class. `new-class` also selects it.
The official term formats are `Fa00` (fall), `Sp00` (spring), and `Sm00`
(summer), where `00` is exactly two digits, such as `Fa26`, `Sp27`, or `Sm26`.
Both class creation and explicit term selection validate this format. Prefixes
are case-insensitive on input and stored/displayed as `Fa`, `Sp`, or `Sm`.
Within a year, terms run Spring → Summer → Fall. `Wi` and `Su` are not accepted.
New classes start with no categories; the requirements do not specify a default
category name. Add the categories and weights you want before adding assignments:

```text
new-class CS420 Sp27 1 "Example course"
add-category Homework 40
add-category Exams 60
add-assignment "HW 1" Homework 100 "First homework"
```

To remove old empty automatic General categories from an existing database,
apply the following migration. General categories containing assignments, or
configured with a weight other than the former default 100, are preserved:

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' < resources/migrations/002-remove-empty-general.sql
```

| Command | Behavior |
| --- | --- |
| `new-class <course> <term> <section> "<description>"` | Create/select a class with no categories; add them explicitly with add-category. |
| `list-classes` | List class identities and enrollment counts. |
| `select-class <course> [<term>] [<section>]` | Select an exact class or the unique section in the latest matching academic term. |
| `show-class` | Show class details, categories, assignments, and roster. |
| `add-category <name> <weight>` | Add a class-unique category with positive weight. |
| `show-categories` | Show configured category weights and percentages of the sum of all configured weights. |
| `add-assignment <name> <category> <points> "<description>"` | Add an assignment with positive maximum points in an existing category. |
| `show-assignments` | List assignments grouped by category, including maximum points and category totals. |
| `create-student <username> <last> <first>` | Create an unenrolled student with a database-generated ID; no class selection required. |
| `add-student <username> <student-id> <last> <first>` | Create/reuse a student identity and enroll atomically; warn after a committed name change. |
| `add-student <username>` | Enroll an existing student in the selected class. |
| `show-students [<string>]` | List/search the selected class roster by name or username. |
| `grade <assignment> <username> <points>` | Insert/replace a grade; allow zero and extra credit, with an extra-credit warning. |
| `student-grades <username>` | Not implemented yet; the shell prints an explicit message. |
| `gradebook` | Not implemented yet; the shell prints an explicit message. |
| `help [<command>]` | List commands or explain one command. |
| `quit` / `exit` | Close resources and exit. |

## Reporting queries and §4 — not implemented

**We did not implement `gradebook` or `student-grades` in the current version.**
Both commands remain recognized by the shell and listed in help, but print
`error: gradebook is not implemented yet` or
`error: student-grades is not implemented yet`. Incorrect argument counts still
produce usage errors. The `grade` command for recording individual scores is
implemented.

D8/§4 reporting is incomplete: there are no total/attempted grade calculations,
reporting queries, reporting views, or assignment/category/overall grade reports.
The former report implementation and its tests have been removed. There are no
implemented reporting queries to quote here.

For an existing database that still contains the old reporting views, remove
only those views without deleting any table data:

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -uroot' < resources/migrations/004-remove-reporting-views.sql
```

## Indexes

These are the indexes present in the schema and sample dump. Composite keys are
listed in column order; the three foreign-key support indexes are created by
InnoDB when the corresponding constraints are created.

| Table / index | Columns | Purpose |
| --- | --- | --- |
| `Students.PRIMARY` | `studentID` | Unique global student identity, with AUTO_INCREMENT for standalone creation; target for enrollment/grade references. |
| `Students.idx_students_name` | `name, studentID` | Supports name-leading ordered access; it does not accelerate the current `LOCATE` substring filters or computed surname sort. |
| `Classes.PRIMARY` | `courseNumber, sectionNumber, term` | Unique class identity and exact class lookup/reference. |
| `Classes.idx_classes_term` | `term, courseNumber, sectionNumber` | Supports the term/course/section listing order. Latest-term selection computes an academic rank and still requires its own ordering. |
| `Categories.PRIMARY` | `courseNumber, sectionNumber, term, name` | Enforces category-name uniqueness within a class and supports class/category joins. |
| `Assignments.PRIMARY` | `courseNumber, sectionNumber, term, name` | Enforces assignment-name uniqueness within a class and supports grade-to-assignment lookup. |
| `Assignments.courseNumber` | `courseNumber, sectionNumber, term, categoryName` | Supports the foreign key to Categories and class/category assignment lookups. |
| `Enrolled.PRIMARY` | `studentID, courseNumber, sectionNumber, term` | Prevents duplicate enrollment and supports student/class lookup and D7. |
| `Enrolled.courseNumber` | `courseNumber, sectionNumber, term` | Supports the class foreign key and class roster/count queries. |
| `Grades.PRIMARY` | `studentID, courseNumber, sectionNumber, term, assignmentName` | Allows one score per enrolled student/assignment and supports per-student score lookups and grade upserts. |
| `Grades.courseNumber` | `courseNumber, sectionNumber, term, assignmentName` | Supports the assignment foreign key and class/assignment grade lookup. |

There is no username index or SQL UNIQUE constraint on usernames. Application
identity operations check for ambiguity; direct SQL can introduce duplicates.

## D7 enforcement

D7 is enforced by **two composite foreign keys on `Grades`**, not solely by
Java validation:

```sql
FOREIGN KEY (courseNumber, sectionNumber, term, assignmentName)
    REFERENCES Assignments(courseNumber, sectionNumber, term, name)
    ON DELETE RESTRICT ON UPDATE RESTRICT,
FOREIGN KEY (studentID, courseNumber, sectionNumber, term)
    REFERENCES Enrolled(studentID, courseNumber, sectionNumber, term)
    ON DELETE RESTRICT ON UPDATE RESTRICT
```

Both keys share the exact same course, section, and term columns. Consequently,
a grade must reference an assignment in that class and a student enrolled in
that same class. MySQL rejects cross-class assignments and unenrolled students
even for direct SQL inserts/updates with foreign-key checking enabled. RESTRICT
also prevents deleting/updating referenced parents into an invalid state. The
Grades primary key prevents duplicate scores for the same student/assignment.

The grade-entry service also checks the assignment and enrollment in the selected
class and performs the write in a transaction. The database constraints remain
the final enforcement layer. As with a normal mysqldump, `dump.sql` temporarily
disables foreign-key checks during restoration and restores the previous setting
afterward; normal application connections leave checking enabled. The test suite
includes a cross-class/unenrolled grade rejection test.

## Known limitations and implementation status

- `gradebook` and `student-grades` are not implemented. D8/§4 reporting is incomplete. Their shell entries and help text explicitly report this status; the other listed commands are implemented.
- The 52-test suite verifies parsing, class/student commands, transactions, D7, category percentages, assignment grouping/totals, class isolation, grade insertion/replacement, zero scores, extra-credit warnings, invalid inputs, and explicit messages for the unimplemented report commands. Interactive terminal behavior is checked separately from the JUnit suite.
- `show-categories` reports percentages across all configured categories, including empty ones. These configured percentages do not implement the missing D8 total/attempted grade calculations.
- There is no general schema-upgrade framework. The standalone-student feature includes `resources/migrations/001-auto-student-id.sql`, empty-default removal includes `002-remove-empty-general.sql`, and old reporting views can be removed with `004-remove-reporting-views.sql`; other schema changes may require a reset, which deletes existing data.
- Academic terms created through the shell must be `Fa00`, `Sp00`, or `Sm00`, with exactly two digits for the year. Automatic latest-term selection assumes all two-digit years are in one century. `list-classes` orders stored term strings; this is not a chronological academic-term sort.
- Usernames are not protected by a database UNIQUE constraint. Student creation and enrollment reject ambiguous identities, but the grade-entry lookup currently takes the first matching enrolled username if direct SQL has introduced duplicates.
- Positive maxima/weights and nonnegative grade inputs are validated by the shell, not SQL CHECK constraints. Direct SQL can bypass those validations. Extra-credit scores may exceed assignment maxima.
- Explicit surnames are stored for shell-created students, but the surname-ordered gradebook report is not implemented.
- No authentication, GUI, or general-purpose import/migration tooling is implemented. There are no shell commands to delete classes/categories/students/assignments, unenroll students, or remove a grade. Class selection and terminal history last only for the current process.
- JLine Ctrl-C cancellation failed a macOS pseudo-terminal smoke check: it can end the session instead of only clearing the line. `quit` and `exit` provide an explicit shutdown path.
- JDBC settings disable TLS and allow public-key retrieval for the local Docker server. The supplied configuration is for local grading/development.
