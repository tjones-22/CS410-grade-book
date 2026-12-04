import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class Database {
    // Read .env from the working directory and open JDBC; no shell export/source is needed.
    public static Connection connect() throws SQLException {
        Dotenv config;
        try {
            config = Dotenv.load();
        } catch (DotenvException exception) {
            // Parser messages can contain file contents; keep credentials out of terminal output.
            throw new SQLException("Cannot read .env; run from the project directory and check its format.", exception);
        }

        String username = requiredSetting(config, "DB_USER");
        String password = requiredSetting(config, "DB_PASSWORD");
        String url = requiredSetting(config, "DB_URL");
        // dotenv-java does not expand references; support the port placeholder shared with Compose.
        String port = setting(config, "MYSQL_PORT");
        url = url.replace("${MYSQL_PORT}", port == null ? "3307" : port);

        return DriverManager.getConnection(url, username, password);
    }

    // Require connection settings without printing their values or silently using root.
    private static String requiredSetting(Dotenv config, String name) throws SQLException {
        String value = setting(config, name);
        if (value == null || value.isBlank()) {
            throw new SQLException("Set a nonempty " + name + " in .env.");
        }
        return value;
    }

    // Match Compose's single-quoted values; dotenv-java 3.2.0 strips only double quotes.
    // Actual environment overrides are already literal values and must not be unquoted.
    private static String setting(Dotenv config, String name) {
        String value = config.get(name);
        if (System.getenv(name) == null && value != null && value.length() >= 2
                && value.startsWith("'") && value.endsWith("'")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    // D4, D5: create/reuse a student by ID and enroll them atomically; reject conflicting identity.
    // The Enrolled primary key prevents duplicate enrollment in the same class.
    public static void addStudentToClass(int studentID, String name, String username,
            String courseNumber, int sectionNumber, String term) throws SQLException {
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement find = connection.prepareStatement(
                    "SELECT name, username FROM Students WHERE studentID = ? FOR UPDATE");
                 PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO Students (studentID, name, username) VALUES (?, ?, ?)");
                 PreparedStatement enroll = connection.prepareStatement(
                    "INSERT INTO Enrolled (studentID, courseNumber, sectionNumber, term)"
                    + " VALUES (?, ?, ?, ?)")) {
                find.setInt(1, studentID);
                boolean exists;
                try (ResultSet rows = find.executeQuery()) {
                    exists = rows.next();
                    if (exists && (!name.equals(rows.getString(1)) || !username.equals(rows.getString(2)))) {
                        throw new SQLException("Student ID already exists with different name or username.");
                    }
                }
                if (!exists) {
                    insert.setInt(1, studentID);
                    insert.setString(2, name);
                    insert.setString(3, username);
                    insert.executeUpdate();
                }
                enroll.setInt(1, studentID);
                enroll.setString(2, courseNumber);
                enroll.setInt(3, sectionNumber);
                enroll.setString(4, term);
                enroll.executeUpdate();
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }

    // D1, D2: create a class and its first category in one transaction, satisfying D2
    // through this application path; roll back both inserts if either fails.
    public static void createClassWithCategory(String courseNumber, int sectionNumber,
            String term, String description, String categoryName, BigDecimal weight)
            throws SQLException {
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement insertClass = connection.prepareStatement(
                    "INSERT INTO Classes (courseNumber, sectionNumber, term, description)"
                    + " VALUES (?, ?, ?, ?)");
                 PreparedStatement insertCategory = connection.prepareStatement(
                    "INSERT INTO Categories (courseNumber, sectionNumber, term, name, weight)"
                    + " VALUES (?, ?, ?, ?, ?)")) {
                insertClass.setString(1, courseNumber);
                insertClass.setInt(2, sectionNumber);
                insertClass.setString(3, term);
                insertClass.setString(4, description);
                insertClass.executeUpdate();

                insertCategory.setString(1, courseNumber);
                insertCategory.setInt(2, sectionNumber);
                insertCategory.setString(3, term);
                insertCategory.setString(4, categoryName);
                insertCategory.setBigDecimal(5, weight);
                insertCategory.executeUpdate();
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }

    // D2: keep at least one category by locking the class before counting/deleting categories.
    // This helper is not currently exposed as a command in Main.run().
    public static void deleteCategory(String courseNumber, int sectionNumber,
            String term, String categoryName) throws SQLException {
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement lockClass = connection.prepareStatement(
                    "SELECT courseNumber FROM Classes"
                    + " WHERE courseNumber = ? AND sectionNumber = ? AND term = ? FOR UPDATE");
                 PreparedStatement categories = connection.prepareStatement(
                    "SELECT name FROM Categories"
                    + " WHERE courseNumber = ? AND sectionNumber = ? AND term = ? FOR UPDATE");
                 PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM Categories WHERE courseNumber = ? AND sectionNumber = ?"
                    + " AND term = ? AND name = ?")) {
                for (PreparedStatement statement : new PreparedStatement[] {lockClass, categories, delete}) {
                    statement.setString(1, courseNumber);
                    statement.setInt(2, sectionNumber);
                    statement.setString(3, term);
                }
                try (ResultSet result = lockClass.executeQuery()) {
                    if (!result.next()) {
                        throw new SQLException("Class does not exist.");
                    }
                }
                int count = 0;
                try (ResultSet result = categories.executeQuery()) {
                    while (result.next()) {
                        count++;
                    }
                }
                if (count <= 1) {
                    throw new SQLException("A class must keep at least one category.");
                }
                delete.setString(4, categoryName);
                if (delete.executeUpdate() != 1) {
                    throw new SQLException("Category does not exist.");
                }
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }
}
