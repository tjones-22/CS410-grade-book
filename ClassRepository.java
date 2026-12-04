import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Manages Classes table inserts, lookups, listings, and parent-row locks for D1/D2. */
public class ClassRepository {
    private final Connection connection;

    /** Represents one query result, including the database's stored class-key spelling. */
    public record ClassInfo(ClassKey key, String description, long enrolled) {}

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
                SELECT c.courseNumber AS course, c.term, c.sectionNumber AS section, c.description,
                       COUNT(e.studentID) AS enrolled
                FROM Classes c LEFT JOIN Enrolled e USING (courseNumber, sectionNumber, term)
                GROUP BY c.courseNumber, c.sectionNumber, c.term, c.description
                ORDER BY c.term, c.courseNumber, c.sectionNumber
                """); ResultSet rows = statement.executeQuery()) {
            handler.handle(rows);
        }
    }

    // D1: find a class by key; preserve stored spelling for case-insensitive MySQL matches.
    public ClassInfo find(ClassKey key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT c.courseNumber, c.sectionNumber, c.term, c.description, COUNT(e.studentID) AS enrolled
                FROM Classes c LEFT JOIN Enrolled e USING (courseNumber, sectionNumber, term)
                WHERE c.courseNumber = ? AND c.sectionNumber = ? AND c.term = ?
                GROUP BY c.courseNumber, c.sectionNumber, c.term, c.description
                """)) {
            key.bind(statement);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? new ClassInfo(
                        new ClassKey(rows.getString(1), rows.getInt(2), rows.getString(3)), rows.getString(4), rows.getLong(5)) : null;
            }
        }
    }

    // D1: find all sections matching an explicit term, or only the most recent academic term.
    // Supported chronology is WiYY, SpYY, SuYY, FaYY; explicit term lookup also accepts legacy terms.
    public List<ClassKey> candidates(String course, String term, Integer section) throws SQLException {
        List<ClassKey> matches = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                WITH candidates AS (
                    SELECT courseNumber, sectionNumber, term,
                           DENSE_RANK() OVER (ORDER BY CAST(RIGHT(term, 2) AS UNSIGNED) DESC,
                               FIELD(LOWER(LEFT(term, 2)), 'wi', 'sp', 'su', 'fa') DESC, term DESC) AS term_rank
                    FROM Classes
                    WHERE courseNumber = ? AND (? IS NULL OR term = ?)
                      AND (? IS NULL OR sectionNumber = ?)
                )
                SELECT courseNumber, sectionNumber, term FROM candidates
                WHERE ? IS NOT NULL OR term_rank = 1 ORDER BY sectionNumber
                """)) {
            statement.setString(1, course);
            statement.setString(2, term);
            statement.setString(3, term);
            statement.setObject(4, section);
            statement.setObject(5, section);
            statement.setString(6, term);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) matches.add(new ClassKey(rows.getString(1), rows.getInt(2), rows.getString(3)));
            }
        }
        return matches;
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
