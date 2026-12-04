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


## Compile and run Java with .env

Run these commands from the project directory, with the Docker database running:

```sh
javac -cp ".:lib/*" Main.java Database.java
java -cp ".:lib/*" Main
```

The application reads `.env` directly using
[dotenv-java 3.2.0](https://github.com/cdimascio/dotenv-java). No `source` or
`export` commands are required. Both dotenv-java and the MySQL driver are
included in `lib/`, so that directory must be on the compile/run classpath.

Set nonempty `DB_URL`, `DB_USER`, and `DB_PASSWORD` values in `.env`.
`Database.connect()` expands `${MYSQL_PORT}` in the JDBC URL (default `3307`)
and supports single- or double-quoted values. Missing or malformed configuration
prints a startup error without exposing file contents. Other variable references
are not expanded by Java. Existing shell variables take precedence; unset any
old `DB_URL`, `DB_USER`, `DB_PASSWORD`, or `MYSQL_PORT` exports once if needed.

## Commands

Enter a command by itself, then answer the prompts. Names and descriptions may
contain spaces.

| Command | Usage |
| --- | --- |
| `new-class` | Enter course number, section, term, description, first category, and weight. Creates and selects the class. |
| `list-classes` | List all classes. |
| `select-class` | Select a class by course number, section, and term. |
| `show-class` | Show the selected class, categories, assignments, and enrolled students. |
| `add-category` | Enter a category name and nonnegative weight for the selected class. |
| `add-assignment` | Enter a name, description, positive maximum points, and existing category name. |
| `add-student` | Enter student ID, name, and username to enroll a student in the selected class. For an existing ID, enter the same name and username. |
| `help` | Display commands. |
| `exit` / `quit` | Close the application. |

Select or create a class before using `show-class`, `add-category`,
`add-assignment`, or `add-student`. Enter usernames without the `@` domain.

Example (one line per prompt):

```text
new-class
CS410
1
Fa26
Databases
Homework
40
list-classes
show-class
exit
```
