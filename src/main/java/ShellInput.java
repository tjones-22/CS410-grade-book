/** Supplies complete command lines; null means end-of-input. */
@FunctionalInterface
public interface ShellInput {
    String readLine(String prompt);

    default void welcome() {
        System.out.println("Gradebook Manager. Type help for commands.");
    }
}
