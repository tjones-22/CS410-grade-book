import java.sql.ResultSet;
import java.sql.SQLException;

/** Defines how formatters consume live results before their table class closes JDBC resources. */
@FunctionalInterface
public interface ResultHandler {
    // Read/format rows before the table class closes their ResultSet and statement.
    void handle(ResultSet rows) throws SQLException;
}
