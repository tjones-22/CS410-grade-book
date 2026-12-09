import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

/**
 * Manages one-line command parsing, validation, dispatch, and transient class selection.
 * Grade reports run in SQL; grade entry remains a TODO and D7 is enforced in resources/schema.sql.
 */
public class CommandShell {
    private final ShellInput input;
    private final ClassTable classes;
    private final CategoryTable categories;
    private final AssignmentTable assignments;
    private final EnrollmentTable enrollments;
    private final StudentTable students;
    private final GradeReportTable reports;
    private final GradebookService service;
    private final CreateStudentCommand createStudent;
    private ClassKey selected;

    // Wire table classes to one shared connection without taking over its lifecycle.
    public CommandShell(Connection connection, Scanner input) {
        this(connection, prompt -> {
            System.out.print(prompt);
            return input.hasNextLine() ? input.nextLine() : null;
        });
    }

    public CommandShell(Connection connection, ShellInput input) {
        this.input = input;
        classes = new ClassTable(connection);
        categories = new CategoryTable(connection);
        assignments = new AssignmentTable(connection);
        enrollments = new EnrollmentTable(connection);
        students = new StudentTable(connection);
        reports = new GradeReportTable(connection);
        service = new GradebookService(connection, classes, categories, students, enrollments);
        createStudent = new CreateStudentCommand(service);
    }

    // Parse each line independently and return to the prompt after a user-caused failure.
    public void run() {
        input.welcome();
        while (true) {
            String prompt = selected == null ? "gradebook> "
                    : "gradebook [" + selected.course() + " " + selected.term() + " / " + selected.section() + "]> ";
            String line = input.readLine(prompt);
            if (line == null) return;
            try {
                List<String> words = CommandParser.parse(line);
                if (!words.isEmpty() && !execute(words)) return;
            } catch (SQLException exception) {
                System.out.println("error: " + DatabaseErrors.message(exception));
            } catch (IllegalArgumentException exception) {
                System.out.println("error: " + exception.getMessage().replaceAll("[\\p{Cntrl}]", " "));
            }
        }
    }

    // Dispatch implemented commands; pending commands remain visible in help without false success.
    private boolean execute(List<String> words) throws SQLException {
        String command = words.getFirst();
        switch (command) {
            case "new-class" -> newClass(words);
            case "list-classes" -> { arguments(words, 1, 1); classes.list(ConsoleOutput::classes); }
            case "select-class" -> selectClass(words);
            case "show-class" -> { arguments(words, 1, 1); showClass(); }
            case "show-categories" -> { arguments(words, 1, 1); categories.listWithPercentages(activeClass(), ConsoleOutput::rows); }
            case "show-assignments" -> { arguments(words, 1, 1); assignments.listByCategory(activeClass(), ConsoleOutput::rows); }
            case "add-category" -> addCategory(words);
            case "add-assignment" -> addAssignment(words);
            case "add-student" -> addStudent(words);
            case "create-student" -> createStudent.execute(words);
            case "show-students" -> showStudents(words);
            case "student-grades" -> {
                arguments(words, 2, 2);
                reports.studentGrades(text(words.get(1), 50), activeClass(), ConsoleOutput::gradeReport);
            }
            case "gradebook" -> {
                arguments(words, 1, 1);
                reports.gradebook(activeClass(), ConsoleOutput::gradeReport);
            }
            case "help" -> {
                arguments(words, 1, 2);
                CommandHelp.print(words.size() == 2 ? words.get(1) : null);
            }
            case "grade" -> {
                grade(words);
            }
            case "quit", "exit" -> { arguments(words, 1, 1); return false; }
            // case "show-assignments" ->
            //     throw new IllegalArgumentException(command + " is not implemented yet; see STATUS.md");
            default -> throw new IllegalArgumentException("unknown command: " + command + "; type help");
        }
        return true;
    }

    // D1: accept exactly the documented arguments and create the class without default categories.
    private void newClass(List<String> words) throws SQLException {
        arguments(words, 5, 5);
        String course = text(words.get(1), 20);
        String term = academicTerm(words.get(2));
        int section = positiveInt(words.get(3));
        ClassKey key = new ClassKey(course, section, term);
        service.createClass(key, text(words.get(4), 255));
        selected = key;
        System.out.println("Class created and selected.");
    }

    // D1: select an explicit section or the unique section in the most recent matching term.
    private void selectClass(List<String> words) throws SQLException {
        arguments(words, 2, 4);
        String course = text(words.get(1), 20);
        String term = words.size() > 2 ? academicTerm(words.get(2)) : null;
        Integer section = words.size() > 3 ? positiveInt(words.get(3)) : null;
        List<ClassKey> matches = classes.candidates(course, term, section);
        if (matches.isEmpty()) throw new IllegalArgumentException("class not found; selection unchanged");
        if (matches.size() > 1) {
            StringBuilder message = new StringBuilder("ambiguous class; specify a term and section. Candidates:");
            for (ClassKey candidate : matches) {
                message.append(" ").append(candidate.course()).append(" ").append(candidate.term())
                        .append(" ").append(candidate.section()).append(";");
            }
            throw new IllegalArgumentException(message.toString());
        }
        selected = matches.getFirst();
        System.out.println("Selected " + selected.course() + " " + selected.term() + " " + selected.section() + ".");
    }

    // D1: reject every class-scoped operation until a class has been selected.
    private ClassKey activeClass() {
        if (selected == null) throw new IllegalArgumentException("no class selected; use select-class");
        return selected;
    }

    // D1-D5: show the active class, its SQL enrollment count, and its existing related records.
    private void showClass() throws SQLException {
        ClassKey key = activeClass();
        ClassTable.ClassInfo found = classes.find(key);
        if (found == null) {
            selected = null;
            throw new IllegalArgumentException("selected class no longer exists; select another class");
        }
        ConsoleOutput.selectedClass(found);
        System.out.println();
        System.out.println("Categories (name | weight)");
        categories.list(key, ConsoleOutput::rows);
        System.out.println();
        System.out.println("Assignments (name | description | maximum points | category)");
        assignments.list(key, ConsoleOutput::rows);
        System.out.println();
        System.out.println("Students (ID | name | username)");
        enrollments.listStudents(key, ConsoleOutput::rows);
        System.out.println();
    }

    // D2: add a category using inline arguments and a strictly positive weight.
    private void addCategory(List<String> words) throws SQLException {
        arguments(words, 3, 3);
        categories.insert(activeClass(), text(words.get(1), 100), positiveDecimal(words.get(2), 5));
        System.out.println("Category added.");
    }

    // D3: use name/category/points/description order and preserve class/category ownership.
    private void addAssignment(List<String> words) throws SQLException {
        arguments(words, 5, 5);
        assignments.insert(activeClass(), text(words.get(1), 100), text(words.get(4), 255),
                positiveDecimal(words.get(3), 8), text(words.get(2), 100));
        System.out.println("Assignment added.");
    }

    // D4, D5: support full identity and bare username forms; warn only after a successful commit.
    private void addStudent(List<String> words) throws SQLException {
        if (words.size() != 2 && words.size() != 5) {
            throw new IllegalArgumentException("usage: " + CommandHelp.usage("add-student"));
        }
        ClassKey key = activeClass();
        String username = text(words.get(1), 50);
        if (username.contains("@")) throw new IllegalArgumentException("username must exclude the @ domain");
        Integer id = words.size() == 5 ? positiveInt(words.get(2)) : null;
        String last = words.size() == 5 ? text(words.get(3), 100) : null;
        String first = words.size() == 5 ? text(words.get(4), 100) : null;
        String warning = service.addStudentToClass(username, id, last, first, key);
        if (warning != null) System.out.println(warning);
        System.out.println("Enrolled " + username + ".");
    }

    // D4, D5: require an active class and pass the optional literal search to the student table class.
    private void showStudents(List<String> words) throws SQLException {
        arguments(words, 1, 2);
        ClassKey key = activeClass();
        String search = words.size() == 2 ? words.get(1) : "";
        students.listStudents(search, key, ConsoleOutput::rows);
    }

    private void grade(List<String> words) throws SQLException {
        arguments(words, 4, 4);
        ClassKey key = activeClass();
        String assignment = text(words.get(1), 100);
        String username = text(words.get(2), 50);
        BigDecimal points = nonNegativeDecimal(words.get(3), 8);

        
        GradebookService.GradeResult result = service.recordGrade(key, assignment, username, points);
        System.out.println();
        //If there is extra credit, print a warning mentioning that the given points 
        //on an assignment exceed its normal maximum amount of points allowed
        if (result.extraCredit() == true) {
            System.out.println("warning: " + points.toPlainString() + " exceeds the " +
            "maximum of " + result.maximum().toPlainString() + " points (extra credit).");
        }
        
        //If a grade is updated, prints a message stating so for the specified 
        //student
        if (result.replaced()) {
            System.out.println("Grade updated for " + username + "."); 
        } //{
            //System.out.println("Grade updated for " + username + "."); 
        //}

        //If a grade is first being recorded for a student, prints a message 
        //stating so
        else {
            System.out.println("Grade recorded for " + username + ".");
        }
        System.out.println();
    }

    // Reject missing or extra arguments without running a partial command.
    private static void arguments(List<String> words, int minimum, int maximum) {
        if (words.size() < minimum || words.size() > maximum) {
            throw new IllegalArgumentException("usage: " + CommandHelp.usage(words.getFirst()));
        }
    }

    // Validate nonempty identifiers/descriptions while keeping control characters out of output.
    private static String text(String value, int maximum) {
        if (value.isBlank() || value.length() > maximum || value.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("text must contain 1-" + maximum + " characters and no control characters");
        }
        return value;
    }

    // Parse positive section numbers and IDs with concise errors instead of Java number exceptions.
    private static int positiveInt(String text) {
        try {
            int value = Integer.parseInt(text);
            if (value > 0) return value;
        } catch (NumberFormatException ignored) { /* Report the common validation error below. */ }
        throw new IllegalArgumentException("section/student ID must be a positive 32-bit integer");
    }

    // Validate DECIMAL inputs without performing any grade calculation in Java.
    private static BigDecimal positiveDecimal(String text, int precision) {
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.signum() > 0 && value.scale() <= 2
                    && value.compareTo(BigDecimal.TEN.pow(precision - 2)) < 0) return value;
        } catch (NumberFormatException ignored) { /* Report the common validation error below. */ }
        throw new IllegalArgumentException("weight/points must be positive, have at most two decimals, and fit DECIMAL(" + precision + ",2)");
    }

    // Validate DECIMAL inputs for points without performing any grade calculation in Java.
    private static BigDecimal nonNegativeDecimal(String text, int precision) {
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.signum() >= 0 && value.scale() <= 2
                    && value.compareTo(BigDecimal.TEN.pow(precision - 2)) < 0) return value;
        } catch (NumberFormatException ignored) { /* Report the common validation error below. */ }
        // throw new IllegalArgumentException("weight/points must be positive, have at most two decimals, and fit DECIMAL(" + precision + ",2)");
        throw new IllegalArgumentException("points must be zero or more, have at most two decimals, and fit DECIMAL(" + precision + ",2)");
    }

    // Use an explicit academic-term convention so default selection has a defined chronological order.
    private static String academicTerm(String text) {
        if (!text.matches("(?i)(Fa|Sp|Sm)[0-9]{2}")) {
            throw new IllegalArgumentException("term must be Fa00, Sp00, or Sm00, with exactly two year digits (for example Fa26)");
        }
        return text.substring(0, 1).toUpperCase(java.util.Locale.ROOT)
                + text.substring(1, 2).toLowerCase(java.util.Locale.ROOT) + text.substring(2);
    }
}
