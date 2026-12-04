import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Manages Students table identity lookup, locking, and creation for D4. */
public class StudentRepository {
    private final Connection connection;

    // Share the connection used by the enrollment repository and transaction service.
    public StudentRepository(Connection connection) {
        this.connection = connection;
    }

    // D4: lock/reuse a matching identity or create a new student; the service commits later.
    public void createOrVerify(int studentID, String name, String username) throws SQLException {
        try (PreparedStatement find = connection.prepareStatement(
                "SELECT name, username FROM Students WHERE studentID = ? FOR UPDATE")) {
            find.setInt(1, studentID);
            try (ResultSet rows = find.executeQuery()) {
                if (rows.next()) {
                    if (!name.equals(rows.getString(1)) || !username.equals(rows.getString(2))) {
                        throw new SQLException("Student ID already exists with different name or username.");
                    }
                    return;
                }
            }
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO Students (studentID, name, username) VALUES (?, ?, ?)")) {
            insert.setInt(1, studentID);
            insert.setString(2, name);
            insert.setString(3, username);
            insert.executeUpdate();
        }
    }
}
