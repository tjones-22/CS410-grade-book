import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Manages checkpoint command prompts, input validation, dispatch, and transient class selection.
 * D6 reporting/grade-entry commands remain TODOs; D7 is enforced in schema.sql.
 */
public class CommandShell {
    private final Scanner input;
    private final ClassRepository classes;
    private final CategoryRepository categories;
    private final AssignmentRepository assignments;
    private final EnrollmentRepository enrollments;
    private final GradebookService service;
    private ClassKey selected;

    // Wire table repositories to the same connection without owning its lifecycle.
    public CommandShell(Connection connection, Scanner input) {
        this.input = input;
        classes = new ClassRepository(connection);
        categories = new CategoryRepository(connection);
        assignments = new AssignmentRepository(connection);
        enrollments = new EnrollmentRepository(connection);
        service = new GradebookService(connection, classes, categories,
                new StudentRepository(connection), enrollments);
    }

    // Dispatch the existing D1-D5 commands and recover from input/database errors.
    public void run() {
        help();
        while (true) {
            System.out.print("gradebook> ");
            if (!input.hasNextLine()) return;
            String command = input.nextLine().trim();
            try {
                switch (command) {
                    case "new-class" -> newClass();
                    case "list-classes" -> classes.list(ConsoleOutput::classes);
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

    // D1, D2: collect a class/category and delegate the atomic workflow to the service.
    private void newClass() throws SQLException {
        String course = ask("Course number", 20);
        int section = positiveInt("Section number");
        String term = ask("Term", 30);
        String description = ask("Description", 255);
        String category = ask("First category name", 100);
        BigDecimal weight = decimal("First category weight", 5, true);
        ClassKey key = new ClassKey(course, section, term);
        service.createClassWithCategory(key, description, category, weight);
        selected = key;
        System.out.println("Class created and selected.");
    }

    // D1: select an existing class using its course/section/term identity.
    private void selectClass() throws SQLException {
        String course = ask("Course number", 20);
        int section = positiveInt("Section number");
        String term = ask("Term", 30);
        ClassKey key = new ClassKey(course, section, term);
        ClassRepository.ClassInfo found = classes.find(key);
        if (found == null) {
            System.out.println("Class not found; selection unchanged.");
            return;
        }
        selected = found.key();
        System.out.println("Selected " + selected.course() + " section " + selected.section() + " " + selected.term() + ".");
    }

    // D1: require an active class before running a class-scoped command.
    private boolean requireClass() {
        if (selected != null) return true;
        System.out.println("Select a class first with select-class or new-class.");
        return false;
    }

    // D1-D5: compose class, category, assignment, and roster displays from their repositories.
    private void showClass() throws SQLException {
        if (!requireClass()) return;
        ClassRepository.ClassInfo found = classes.find(selected);
        if (found == null) {
            selected = null;
            System.out.println("Selected class no longer exists. Select another class.");
            return;
        }
        ConsoleOutput.selectedClass(selected, found.description());
        System.out.println("Categories (name | weight)");
        categories.list(selected, ConsoleOutput::rows);
        System.out.println("Assignments (name | description | maximum points | category)");
        assignments.list(selected, ConsoleOutput::rows);
        System.out.println("Students (ID | name | username)");
        enrollments.listStudents(selected, ConsoleOutput::rows);
    }

    // D2: collect category input and delegate the single-table insert.
    private void addCategory() throws SQLException {
        if (!requireClass()) return;
        String name = ask("Category name", 100);
        BigDecimal weight = decimal("Weight", 5, true);
        categories.insert(selected, name, weight);
        System.out.println("Category added.");
    }

    // D3: collect assignment input; the repository and foreign keys preserve category ownership.
    private void addAssignment() throws SQLException {
        if (!requireClass()) return;
        String name = ask("Assignment name", 100);
        String description = ask("Description", 255);
        BigDecimal points = decimal("Maximum points", 8, false);
        String category = ask("Existing category name", 100);
        assignments.insert(selected, name, description, points, category);
        System.out.println("Assignment added.");
    }

    // D4, D5: collect identity and delegate atomic creation/reuse plus enrollment to the service.
    private void addStudent() throws SQLException {
        if (!requireClass()) return;
        int id = positiveInt("Student ID");
        String name = ask("Student name", 100);
        String username = ask("Username (before @)", 50);
        if (username.contains("@")) throw new IllegalArgumentException("Enter only the email prefix.");
        service.addStudentToClass(id, name, username, selected);
        System.out.println("Student enrolled in selected class.");
    }
}
