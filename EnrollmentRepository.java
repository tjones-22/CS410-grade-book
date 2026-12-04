import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Manages Enrolled table inserts and roster queries for D5; its key supports D7 integrity. */
public class EnrollmentRepository {
    private final Connection connection;

    // Share the session so student creation and enrollment can commit or roll back together.
    public EnrollmentRepository(Connection connection) {
        this.connection = connection;
    }

    // D5: enroll one existing student in a class; the primary key rejects repeat enrollment.
    public void insert(int studentID, ClassKey key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO Enrolled (courseNumber, sectionNumber, term, studentID)
                VALUES (?, ?, ?, ?)
                """)) {
            key.bind(statement);
            statement.setInt(4, studentID);
            statement.executeUpdate();
        }
    }

    // D4, D5: join enrollment to identity data when displaying a class's roster.
    public void listStudents(ClassKey key, ResultHandler handler) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT s.studentID, s.name, s.username FROM Students s
                JOIN Enrolled e ON e.studentID = s.studentID
                WHERE e.courseNumber = ? AND e.sectionNumber = ? AND e.term = ?
                ORDER BY s.name, s.studentID
                """)) {
            key.bind(statement);
            try (ResultSet rows = statement.executeQuery()) { handler.handle(rows); }
        }
    }
}
