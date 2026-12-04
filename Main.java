import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.NoSuchElementException;
import java.util.Scanner;

// D1-D5 command shell: manages classes, categories, assignments, students, and enrollment.
// D6 grade-entry/reporting methods are not implemented in this checkpoint.
// D7 is enforced by the Grades foreign keys in schema.sql, not by a Java method.
public class Main {
    private final Connection connection;
    private final Scanner input;
    private String course;
    private int section;
    private String term;

    // Keep the JDBC connection and terminal input used by the command shell.
    Main(Connection connection, Scanner input) {
        this.connection = connection;
        this.input = input;
    }

    // Open the database connection, start the shell, and close resources on exit.
    public static void main(String[] args) {
        try (Connection connection = Database.connect(); Scanner input = new Scanner(System.in)) {
            System.out.println("Connected to " + connection.getCatalog() + "!");
            new Main(connection, input).run();
        } catch (SQLException exception) {
            System.err.println("Could not connect to MySQL: " + exception.getMessage());
            System.exit(1);
        }
    }

    // Dispatch the implemented D1-D5 commands and recover from input/database errors.
    void run() {
        help();
        while (true) {
            System.out.print("gradebook> ");
            if (!input.hasNextLine()) return;
            String command = input.nextLine().trim();
            try {
                switch (command) {
                    case "new-class" -> newClass();
                    case "list-classes" -> listClasses();
                    case "select-class" -> selectClass();
                    case "show-class" -> showClass();
                    case "add-category" -> addCategory();
                    case "add-assignment" -> addAssignment();
                    case "add-student" -> addStudent();
                    case "help" -> help();
                    case "exit", "quit" -> { return; }
                    case "" -> { }
                    default -> System.out.println("Unknown command. Type help for commands.");
                }
            } catch (SQLException exception) {
                System.out.println("Database error: " + exception.getMessage());
            } catch (IllegalArgumentException exception) {
                System.out.println("Invalid input: " + exception.getMessage());
            } catch (NoSuchElementException exception) {
                return; // End of input during a prompt; no partial command is saved.
            }
        }
    }

    // List the commands currently available in this checkpoint.
    private static void help() {
        System.out.println("Commands: new-class, list-classes, select-class, show-class,");
        System.out.println("          add-category, add-assignment, add-student, help, exit");
        System.out.println("Enter a command by itself, then answer the prompts.");
    }

    // Read and validate required text for the D1-D5 command arguments.
    private String ask(String prompt, int maxLength) {
        System.out.print(prompt + ": ");
        String value = input.nextLine().trim();
        if (value.isEmpty() || value.length() > maxLength) {
            throw new IllegalArgumentException(prompt + " must contain 1–" + maxLength + " characters.");
        }
        return value;
    }

    // Validate positive section numbers (D1) and student IDs (D4).
    private int positiveInt(String prompt) {
        int value = Integer.parseInt(ask(prompt, 10));
        if (value <= 0) {
            throw new IllegalArgumentException(prompt + " must be positive.");
        }
        return value;
    }

    // Validate DECIMAL input for category weights (D2) and assignment maxima (D3).
    private BigDecimal decimal(String prompt, int precision, boolean allowZero) {
        BigDecimal value = new BigDecimal(ask(prompt, 30));
        if (value.signum() < 0 || (!allowZero && value.signum() == 0)
                || value.scale() > 2 || value.compareTo(BigDecimal.TEN.pow(precision - 2)) >= 0) {
            throw new IllegalArgumentException(prompt + " must be "
                    + (allowZero ? "nonnegative" : "positive")
                    + ", fit DECIMAL(" + precision + ",2), and have at most two decimal places.");
        }
        return value;
    }

    // D1, D2: collect a class and its first category, create both atomically, and select the class.
    private void newClass() throws SQLException {
        String newCourse = ask("Course number", 20);
        int newSection = positiveInt("Section number");
        String newTerm = ask("Term", 30);
        String description = ask("Description", 255);
        String category = ask("First category name", 100);
        BigDecimal weight = decimal("First category weight", 5, true);
        Database.createClassWithCategory(newCourse, newSection, newTerm, description, category, weight);
        course = newCourse;
        section = newSection;
        term = newTerm;
        System.out.println("Class created and selected.");
    }

    // D1: list the stored classes by term, course number, and section.
    private void listClasses() throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT courseNumber, sectionNumber, term, description FROM Classes"
                + " ORDER BY term, courseNumber, sectionNumber");
             ResultSet rows = statement.executeQuery()) {
            boolean found = false;
            while (rows.next()) {
                found = true;
                System.out.printf("%s | section %d | %s | %s%n", rows.getString(1),
                        rows.getInt(2), rows.getString(3), rows.getString(4));
            }
            if (!found) System.out.println("No classes found.");
        }
    }

    // D1: select an existing class using its course/section/term identity.
    private void selectClass() throws SQLException {
        String newCourse = ask("Course number", 20);
        int newSection = positiveInt("Section number");
        String newTerm = ask("Term", 30);
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT courseNumber, sectionNumber, term FROM Classes"
                + " WHERE courseNumber = ? AND sectionNumber = ? AND term = ?")) {
            statement.setString(1, newCourse);
            statement.setInt(2, newSection);
            statement.setString(3, newTerm);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    System.out.println("Class not found; selection unchanged.");
                    return;
                }
                course = rows.getString(1);
                section = rows.getInt(2);
                term = rows.getString(3);
            }
        }
        System.out.println("Selected " + course + " section " + section + " " + term + ".");
    }

    // D1: require an active class before running a class-scoped command.
    private boolean requireClass() {
        if (course != null) return true;
        System.out.println("Select a class first with select-class or new-class.");
        return false;
    }

    // D1: bind the selected class key to a prepared statement without SQL interpolation.
    private void bindClass(PreparedStatement statement) throws SQLException {
        statement.setString(1, course);
        statement.setInt(2, section);
        statement.setString(3, term);
    }

    // D1-D5: show the selected class, its categories/assignments, and enrolled student identities.
    private void showClass() throws SQLException {
        if (!requireClass()) return;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT description FROM Classes"
                + " WHERE courseNumber = ? AND sectionNumber = ? AND term = ?")) {
            bindClass(statement);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    course = null;
                    System.out.println("Selected class no longer exists. Select another class.");
                    return;
                }
                System.out.printf("%s | section %d | %s | %s%n", course, section, term, rows.getString(1));
            }
        }
        printRows("Categories (name | weight)",
                "SELECT name, weight FROM Categories WHERE courseNumber = ? AND sectionNumber = ?"
                + " AND term = ? ORDER BY name");
        printRows("Assignments (name | description | maximum points | category)",
                "SELECT name, description, pValue, categoryName FROM Assignments"
                + " WHERE courseNumber = ? AND sectionNumber = ? AND term = ? ORDER BY name");
        printRows("Students (ID | name | username)",
                "SELECT s.studentID, s.name, s.username FROM Students s"
                + " JOIN Enrolled e ON e.studentID = s.studentID"
                + " WHERE e.courseNumber = ? AND e.sectionNumber = ? AND e.term = ?"
                + " ORDER BY s.name, s.studentID");
    }

    // Format class-scoped result sets used to display D2-D5 data.
    private void printRows(String heading, String sql) throws SQLException {
        System.out.println(heading);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bindClass(statement);
            try (ResultSet rows = statement.executeQuery()) {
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
    }

    // D2: add a named, weighted category to the selected class.
    private void addCategory() throws SQLException {
        if (!requireClass()) return;
        String name = ask("Category name", 100);
        BigDecimal weight = decimal("Weight", 5, true);
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO Categories (courseNumber, sectionNumber, term, name, weight)"
                + " VALUES (?, ?, ?, ?, ?)")) {
            bindClass(statement);
            statement.setString(4, name);
            statement.setBigDecimal(5, weight);
            statement.executeUpdate();
        }
        System.out.println("Category added.");
    }

    // D3: add an assignment; the category foreign key requires a category in the same class.
    private void addAssignment() throws SQLException {
        if (!requireClass()) return;
        String name = ask("Assignment name", 100);
        String description = ask("Description", 255);
        BigDecimal points = decimal("Maximum points", 8, false);
        String category = ask("Existing category name", 100);
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO Assignments (courseNumber, sectionNumber, term, name, description,"
                + " pValue, categoryName) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            bindClass(statement);
            statement.setString(4, name);
            statement.setString(5, description);
            statement.setBigDecimal(6, points);
            statement.setString(7, category);
            statement.executeUpdate();
        }
        System.out.println("Assignment added.");
    }

    // D4, D5: collect student identity and delegate atomic student creation/reuse plus enrollment.
    private void addStudent() throws SQLException {
        if (!requireClass()) return;
        int id = positiveInt("Student ID");
        String name = ask("Student name", 100);
        String username = ask("Username (before @)", 50);
        if (username.contains("@")) throw new IllegalArgumentException("Enter only the email prefix.");
        Database.addStudentToClass(id, name, username, course, section, term);
        System.out.println("Student enrolled in selected class.");
    }
}
