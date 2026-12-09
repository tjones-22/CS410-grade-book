import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Manages Students table identity lookup, locking, creation, and name updates for D4. */
public class StudentTable {
    private final Connection connection;

    /** Represents one student identity read for an enrollment transaction. */
    public record StudentInfo(int studentID, String name, String username, String lastName) {}

    // Share the connection used by the enrollment table class and transaction service.
    public StudentTable(Connection connection) {
        this.connection = connection;
    }

    // D4: lock username matches before creating/updating; reject ambiguous legacy duplicates.
    public StudentInfo findByUsernameForUpdate(String username) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT studentID, name, username, lastName FROM Students WHERE username = ? FOR UPDATE")) {
            statement.setString(1, username);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) return null;
                StudentInfo student = new StudentInfo(rows.getInt(1), rows.getString(2), rows.getString(3), rows.getString(4));
                if (rows.next()) throw new IllegalArgumentException("username matches multiple students; repair the duplicate records");
                return student;
            }
        }
    }

   

    public void listStudents(String search, ClassKey key, ResultHandler handler) throws SQLException {
        String filter = search == null ? "" : search;
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT s.studentID, s.name, s.username
                FROM Students s JOIN Enrolled e ON e.studentID = s.studentID
                WHERE e.courseNumber = ? AND e.sectionNumber = ? AND e.term = ?
                  AND (? = '' OR LOCATE(LOWER(?), LOWER(s.username)) > 0
                              OR LOCATE(LOWER(?), LOWER(s.name)) > 0)
                ORDER BY s.name, s.studentID
                """)) {
            key.bind(statement);
            statement.setString(4, filter);
            statement.setString(5, filter);
            statement.setString(6, filter);
            try (ResultSet rows = statement.executeQuery()) {
                handler.handle(rows);
            }
        }
    }


    // D4: store the combined name and explicit surname; the primary key rejects an occupied ID.
    public void insert(int studentID, String name, String username, String lastName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO Students (studentID, name, username, lastName) VALUES (?, ?, ?, ?)")) {
            statement.setInt(1, studentID);
            statement.setString(2, name);
            statement.setString(3, username);
            statement.setString(4, lastName);
            statement.executeUpdate();
        }
    }

    /** Create an identity without enrollment and return the ID allocated by MySQL. */
    public int insertGenerated(String name, String username, String lastName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO Students (name, username, lastName) VALUES (?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, username);
            statement.setString(3, lastName);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("MySQL did not return a generated student ID.");
                return keys.getInt(1);
            }
        }
    }

    // D4: update the combined name and surname while preserving student ID and username.
    public void updateName(int studentID, String name, String lastName) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE Students SET name = ?, lastName = ? WHERE studentID = ?")) {
            statement.setString(1, name);
            statement.setString(2, lastName);
            statement.setInt(3, studentID);
            statement.executeUpdate();
        }
    }
}
