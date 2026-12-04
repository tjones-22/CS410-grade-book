import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Manages Classes table inserts, lookups, listings, and parent-row locks for D1/D2. */
public class ClassRepository {
    private final Connection connection;

    /** Represents one query result, including the database's stored class-key spelling. */
    public record ClassInfo(ClassKey key, String description) {}

    // Share the session used by the other table repositories and the service.
    public ClassRepository(Connection connection) {
        this.connection = connection;
    }

    // D1: insert a class, relying on the composite primary key to reject duplicates.
    public void insert(ClassKey key, String description) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO Classes (courseNumber, sectionNumber, term, description)
                VALUES (?, ?, ?, ?)
                """)) {
            key.bind(statement);
            statement.setString(4, description);
            statement.executeUpdate();
        }
    }

    // D1: stream classes in term/course/section order to the output formatter.
    public void list(ResultHandler handler) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT courseNumber, sectionNumber, term, description FROM Classes
                ORDER BY term, courseNumber, sectionNumber
                """); ResultSet rows = statement.executeQuery()) {
            handler.handle(rows);
        }
    }

    // D1: find a class by key; preserve stored spelling for case-insensitive MySQL matches.
    public ClassInfo find(ClassKey key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT courseNumber, sectionNumber, term, description FROM Classes
                WHERE courseNumber = ? AND sectionNumber = ? AND term = ?
                """)) {
            key.bind(statement);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? new ClassInfo(
                        new ClassKey(rows.getString(1), rows.getInt(2), rows.getString(3)), rows.getString(4)) : null;
            }
        }
    }

    // D2: lock a parent class while the service checks whether a category can be deleted.
    public void lock(ClassKey key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT courseNumber FROM Classes
                WHERE courseNumber = ? AND sectionNumber = ? AND term = ? FOR UPDATE
                """)) {
            key.bind(statement);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) throw new SQLException("Class does not exist.");
            }
        }
    }
}
