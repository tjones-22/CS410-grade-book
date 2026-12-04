import java.sql.Connection;
import java.sql.SQLException;
import java.util.Scanner;

/** Manages application startup, JDBC/input resource lifetime, and command-shell execution. */
public class Main {
    // Open one JDBC session and close it cleanly when the shell exits or input ends.
    public static void main(String[] args) {
        try (Connection connection = Database.connect(); Scanner input = new Scanner(System.in)) {
            System.out.println("Connected to " + connection.getCatalog() + "!");
            new CommandShell(connection, input).run();
        } catch (SQLException exception) {
            System.err.println("error: could not connect to MySQL: " + exception.getMessage());
            System.exit(1);
        }
    }
}
