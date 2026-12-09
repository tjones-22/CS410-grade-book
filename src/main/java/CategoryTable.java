import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Manages Categories table inserts, listings, locks/counts, and deletion for D2. */
public class CategoryTable {
    private final Connection connection;

    // Share the connection whose transaction is owned by the service.
    public CategoryTable(Connection connection) {
        this.connection = connection;
    }

    // D2: insert one weighted category belonging to an existing class.
    public void insert(ClassKey key, String name, BigDecimal weight) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO Categories (courseNumber, sectionNumber, term, name, weight)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            key.bind(statement);
            statement.setString(4, name);
            statement.setBigDecimal(5, weight);
            statement.executeUpdate();
        }
    }

    // D2: stream the selected class's category names and weights for display.
    public void list(ClassKey key, ResultHandler handler) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT name, weight FROM Categories
                WHERE courseNumber = ? AND sectionNumber = ? AND term = ? ORDER BY name
                """)) {
            key.bind(statement);
            try (ResultSet rows = statement.executeQuery()) { handler.handle(rows); }
        }
    }

    // D2: lock and count categories within the service's deletion transaction.
    public int lockAndCount(ClassKey key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT name FROM Categories
                WHERE courseNumber = ? AND sectionNumber = ? AND term = ? FOR UPDATE
                """)) {
            key.bind(statement);
            try (ResultSet rows = statement.executeQuery()) {
                int count = 0;
                while (rows.next()) count++;
                return count;
            }
        }
    }

    // Delete one category after the service has checked D2's minimum-category rule.
    public void delete(ClassKey key, String name) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                DELETE FROM Categories
                WHERE courseNumber = ? AND sectionNumber = ? AND term = ? AND name = ?
                """)) {
            key.bind(statement);
            statement.setString(4, name);
            if (statement.executeUpdate() != 1) throw new SQLException("Category does not exist.");
        }
    }

    // D2
    public void listWithPercentages(ClassKey key, ResultHandler handler) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            SELECT name, weight, ROUND(100 * weight / SUM(weight) OVER (), 2) AS percentage FROM Categories
            WHERE courseNumber = ? AND sectionNumber = ? AND term = ? ORDER BY name
            """)) {
                key.bind(statement);
                try (ResultSet rows = statement.executeQuery()) { handler.handle(rows); }
            }
    }
}
