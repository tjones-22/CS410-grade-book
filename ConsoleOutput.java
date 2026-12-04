import java.sql.ResultSet;
import java.sql.SQLException;

/** Manages console formatting of live query results without storing academic state or executing SQL. */
public class ConsoleOutput {
    // D1: display classes using the existing checkpoint output format.
    public static void classes(ResultSet rows) throws SQLException {
        boolean found = false;
        while (rows.next()) {
            found = true;
            System.out.printf("%s | section %d | %s | %s%n", rows.getString(1),
                    rows.getInt(2), rows.getString(3), rows.getString(4));
        }
        if (!found) System.out.println("No classes found.");
    }

    // Display a selected class and its description.
    public static void selectedClass(ClassKey key, String description) {
        System.out.printf("%s | section %d | %s | %s%n", key.course(), key.section(), key.term(), description);
    }

    // Format category, assignment, or roster rows before their JDBC resources are closed.
    public static void rows(ResultSet rows) throws SQLException {
        boolean found = false;
        int columns = rows.getMetaData().getColumnCount();
        while (rows.next()) {
            found = true;
            for (int i = 1; i <= columns; i++) {
                if (i > 1) System.out.print(" | ");
                System.out.print(rows.getString(i));
            }
            System.out.println();
        }
        if (!found) System.out.println("  (none)");
    }
}
