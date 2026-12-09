import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Manages Assignments table inserts and listings; foreign keys enforce D3 ownership. */
public class AssignmentTable {
    private final Connection connection;

    // Use the application's shared JDBC connection without taking ownership of its lifecycle.
    public AssignmentTable(Connection connection) {
        this.connection = connection;
    }

    // D3: insert a class-unique assignment in a category belonging to that class.
    public void insert(ClassKey key, String name, String description, BigDecimal points,
            String category) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO Assignments (courseNumber, sectionNumber, term, name, description,
                                         pValue, categoryName) VALUES (?, ?, ?, ?, ?, ?, ?)
                """)) {
            key.bind(statement);
            statement.setString(4, name);
            statement.setString(5, description);
            statement.setBigDecimal(6, points);
            statement.setString(7, category);
            statement.executeUpdate();
        }
    }

    // D3: stream the selected class's assignments without doing display work here.
    public void list(ClassKey key, ResultHandler handler) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT name, description, pValue, categoryName FROM Assignments
                WHERE courseNumber = ? AND sectionNumber = ? AND term = ? ORDER BY name
                """)) {
            key.bind(statement);
            try (ResultSet rows = statement.executeQuery()) { handler.handle(rows); }
        }
    }

    /**
     * D3: lists the categories that assignments fall into with their name, description, and point values
     * 
     * @param key - the designated class
     * @param handler - a handler for executing the SQL query
     * @throws SQLException
     */ 
    public void listByCategory(ClassKey key, ResultHandler handler) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            SELECT c.name AS category, COALESCE(a.name, '(none)') AS assignment, a.description, a.pValue AS points, SUM(COALESCE(a.pValue, 0)) OVER (PARTITION BY c.name) AS category_total FROM Categories c
            LEFT JOIN Assignments a ON a.courseNumber = c.courseNumber AND a.sectionNumber = c.sectionNumber
            AND a.term = c.term AND a.categoryName = c.name
            WHERE c.courseNumber = ? AND c.sectionNumber = ? AND c.term = ? ORDER BY c.name, a.name
        """)) {
            key.bind(statement);
            try (ResultSet rows = statement.executeQuery()) { handler.handle(rows); }
        }
    }
}
