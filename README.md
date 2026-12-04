# CS 410 - Gradebook

## Start MySQL with Docker Compose

Requires Docker Desktop running, Docker Compose v2 or later, and Java 21 for
running the application. The database uses the official Docker Hub
[`mysql:8.4` image](https://hub.docker.com/_/mysql).

Open Docker Desktop and wait until its engine is running. Open a terminal in
this project directory (the folder containing `docker-compose.yml` and
`schema.sql`). You do not need to start your native MySQL server.

### First startup

1. Create your local environment file if one does not already exist:

   ```dotenv
   # Docker administrator account
   MYSQL_ROOT_PASSWORD='choose-a-root-password'

   # Account shared by Docker and the Java application
   DB_USER=gradebook
   DB_PASSWORD='choose-an-application-password'

   MYSQL_PORT=3307
   DB_URL="jdbc:mysql://127.0.0.1:${MYSQL_PORT}/university?allowPublicKeyRetrieval=true&useSSL=false"
   ```

   `.env` is ignored by Git; commit only `.env.example`. Keep passwords single-quoted and avoid a
   literal single quote in their value. Do not add trailing backslashes to lines.

   | Variable | Purpose |
   | --- | --- |
   | `MYSQL_ROOT_PASSWORD` | Initial administrator password for this Docker database. |
   | `DB_USER` | Application account created by MySQL; use `gradebook`, not `root`. |
   | `DB_PASSWORD` | Initial application account password; also read by Java. |
   | `MYSQL_PORT` | Published local port; defaults to `3307` to avoid native MySQL on `3306`. |
   | `DB_URL` | JDBC connection URL; derives its port from `MYSQL_PORT`. |

2. Start MySQL and wait for the schema and application account to be ready:

   ```sh
   docker compose config --quiet
   docker compose up -d --wait --wait-timeout 180 mysql

   ```

   The first command checks the configuration without printing passwords. The
   second pulls the image if needed, creates the container and persistent data
   volume, runs `schema.sql` on the empty volume, and waits for MySQL to be ready..

   Compose reads `.env` automatically and passes the required values to MySQL;
   you do not need to source `.env` just to start Docker.
   The service binds only to `127.0.0.1`; the default address is
   `127.0.0.1:3307`, database `university`. These are local development settings.


## Build and run Java with .env

With JDK 21 or later installed, build from a clean checkout with one command:

```sh
./build.sh
```

The script compiles the Java sources for Java 21 and creates
`build/gradebook.jar`. It uses the vendored MySQL Connector/J and dotenv-java
JARs in `lib/`; no Maven, Gradle, network download, `.env`, or running database
is needed to build. The script runs with a POSIX shell on macOS/Linux (or Git
Bash/WSL on Windows). Generated build files are ignored by Git.

Start the Docker database as above, configure `.env`, and run from the project
directory:

```sh
java -jar build/gradebook.jar
```

Keep `lib/` alongside the project's `build/` directory: the executable JAR's
manifest references those vendored dependencies. Rebuild after source changes.

The application reads `.env` directly using
[dotenv-java 3.2.0](https://github.com/cdimascio/dotenv-java). No `source` or
`export` commands are required. Both dotenv-java and the MySQL driver are
included in `lib/` and are added to the classpath by the build/manifest.

Set nonempty `DB_URL`, `DB_USER`, and `DB_PASSWORD` values in `.env`.
`Database.connect()` expands `${MYSQL_PORT}` in the JDBC URL (default `3307`)
and supports single- or double-quoted values. Missing or malformed configuration
prints a startup error without exposing file contents. Other variable references
are not expanded by Java. Existing shell variables take precedence; unset any
old `DB_URL`, `DB_USER`, `DB_PASSWORD`, or `MYSQL_PORT` exports once if needed.

## Code organization

Each class has Javadoc describing what it manages:

| Class | Responsibility |
| --- | --- |
| `Main` | Open/close application resources and start the command shell. |
| `Database` | Read connection settings from `.env` and create JDBC connections. |
| `CommandShell` | Dispatch inline commands, validate arguments, and track the selected class. |
| `CommandParser` | Tokenize one line with quoted/escaped arguments. |
| `CommandHelp` | Document required commands and clearly mark pending commands. |
| `DatabaseErrors` | Translate SQL failures into concise `error:` messages. |
| `ClassRepository` | SQL operations on `Classes` (D1). |
| `CategoryRepository` | SQL operations on `Categories` (D2). |
| `AssignmentRepository` | SQL operations on `Assignments` (D3). |
| `StudentRepository` | Lock/look up student identities and create/update names in `Students` (D4). |
| `EnrollmentRepository` | Enrollment inserts and roster queries (D5). |
| `GradebookService` | Transactions and business rules involving multiple tables. |
| `ConsoleOutput` | Format live query results for the terminal. |
| `ClassKey` | Represent and bind the course/section/term key. |
| `ResultHandler` | Let a formatter read results before JDBC resources close. |

Table repositories share one connection and do not commit or close it.
`GradebookService` creates a class with its first category atomically, creates
or reuses a student with enrollment atomically, and protects the last category
when deleting. These operations must go through the service so rollback covers
all participating tables. Read queries can still join related tables, as the
roster query does. Academic data remains in MySQL; only the current selection
and transient query results are held in Java.

Existing commands and `show-students` use the assignment's one-line syntax.
Category/assignment listing commands, grade entry, and grade reports remain
TODOs in `STATUS.md`. No grade-calculation
logic is implemented by this command update. D7 remains enforced by the schema's
foreign keys.

### Run the JUnit 5 tests

With Docker Desktop running and `.env` configured, run:

```sh
./test.sh
```

This builds the application, compiles the tests, creates a separate MySQL
container with its own volume and an available local port, and runs **39 JUnit
Jupiter tests**. It removes that test container and volume automatically on
success or failure. Your normal Docker database is not used or changed. Test
reports are written to `build/test-reports/`; a test/build/startup failure returns
a nonzero exit status.

The suite uses JUnit **5.11.4** via the vendored
`tests/lib/junit-platform-console-standalone-1.11.4.jar`, following the
[JUnit Console Launcher documentation](https://docs.junit.org/5.11.4/user-guide/#running-tests-console-launcher).
No Maven, Gradle, or test dependency download is required. The runner is a
test-only dependency and is not added to the application JAR's manifest.

The JUnit suites cover parser escaping/quoting; every existing command's inline
arguments; enrollment counts; chronological/ambiguous class selection; validation
and SQL-looking text; student name updates and rollback; persistence through a
second connection; SQL/runtime transaction failures; D7; and ResultSet cleanup.
The test script sets `DB_TEST_URL`/`DB_URL` to its temporary server; no manual
shell exports are needed. Running the test class directly requires those URLs
to explicitly identify a disposable database.

## Commands

Enter one complete command per line. Put arguments containing spaces in double
quotes. Within arguments, `\"` represents a literal quote and `\\` a literal
backslash. Blank lines are ignored; invalid input prints `error:` and returns
to the prompt. Each successful mutation confirms its result.

| Command | Behavior |
| --- | --- |
| `new-class <course> <term> <section> "<description>"` | Create and select a class, together with an empty `General` category of weight 100. Duplicate class keys fail. |
| `list-classes` | List every class and its enrollment count, ordered by stored term then course. |
| `select-class <course> [<term>] [<section>]` | Choose an exact section or the unique section in the latest matching term. Ambiguity lists candidates; failed selections preserve the previous class. |
| `show-class` | Show the active class and enrollment count, followed by its existing categories, assignments, and roster. Error if no class is selected. |
| `add-category <name> <weight>` | Add a class-unique category with strictly positive weight. |
| `add-assignment <name> <category> <points> "<description>"` | Add a class-unique assignment in an existing category of that class. Maximum points must be positive; description is last. |
| `add-student <username> <student-id> <last> <first>` | Create/reuse a global student identity and enroll atomically. A changed name is updated with an old/new warning after commit. The ID must match an existing username. |
| `add-student <username>` | Enroll an existing student without creating or renaming one. Unknown usernames and duplicate enrollment fail. |
| `show-students [<string>]` | List enrolled students in the active class, or search names/usernames by a case-insensitive literal substring. Quote search text containing spaces. |
| `help [<command>]` | List all required commands or explain one. Commands still pending are explicitly marked as not implemented. |
| `exit` / `quit` | Close resources and exit; end-of-input works the same way. |

`new-class` accepts academic terms `WiYY`, `SpYY`, `SuYY`, or `FaYY` (case
insensitive), such as `Fa26`. Latest-term selection compares the two-digit year
first, then winter/spring/summer/fall within that year; it assumes one century.
Explicit `select-class` term lookup also supports legacy stored term strings.
All class-scoped commands need a selected class; `new-class` selects its new
class automatically.

The initial `General` category keeps D2 satisfied without extra arguments. Leave
it empty when using your own categories. Future grade reports must exclude empty
categories according to the assignment; this update does not calculate grades.

Student names are stored as `first + " " + last` in the existing `Students.name`
column, with a combined maximum of 100 characters. Both argument forms look up
by username. A duplicate enrollment rolls back name changes and emits no name
update warning. Username uniqueness is maintained by the transactional application
workflow; the schema's removed username UNIQUE rule has not been reintroduced.
Direct SQL can still introduce duplicate usernames; the application rejects an
ambiguous username rather than choosing an arbitrary identity.

Example (each line is a complete command):

```text
new-class CS410 Fa26 1 "Databases"
add-category homework 40
add-category exam 60
add-assignment "HW 1" homework 100 "First homework"
add-student tristan 2001 Jones Tristan
list-classes
show-class
help add-student
quit
```

After restarting, select the class again before inspecting its records:

```text
select-class CS410
show-class
quit
```
