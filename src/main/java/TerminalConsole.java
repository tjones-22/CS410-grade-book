import java.io.IOException;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.reader.impl.DefaultHighlighter;
import org.jline.reader.impl.DefaultParser;
import org.jline.reader.impl.completer.StringsCompleter;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.jline.utils.AttributedString;
import org.jline.utils.AttributedStringBuilder;
import org.jline.utils.AttributedStyle;

/** JLine presentation and editing for an interactive terminal; no academic state is stored here. */
public final class TerminalConsole implements ShellInput, AutoCloseable {
    private final Terminal terminal;
    private final LineReader reader;
    private final boolean color;

    public TerminalConsole() throws IOException {
        terminal = TerminalBuilder.builder().system(true).nativeSignals(true).build();
        color = System.getenv("NO_COLOR") == null && !terminal.getType().startsWith("dumb");
        StringsCompleter commands = new StringsCompleter(CommandHelp.names());
        DefaultParser parser = new DefaultParser();
        // Execution still uses CommandParser, including its existing one-line quote errors.
        parser.setQuoteChars(new char[] {'"'});
        parser.setEofOnUnclosedQuote(false);
        parser.setEofOnEscapedNewLine(false);
        reader = LineReaderBuilder.builder().terminal(terminal).appName("gradebook")
                .parser(parser)
                .completer((r, line, candidates) -> {
                    if (line.wordIndex() == 0 || (line.wordIndex() == 1 && line.words().getFirst().equals("help"))) {
                        commands.complete(r, line, candidates);
                    }
                })
                .highlighter(new DefaultHighlighter() {
                    @Override public AttributedString highlight(LineReader r, String buffer) {
                        if (!color) return new AttributedString(buffer);
                        int start = 0;
                        while (start < buffer.length() && Character.isWhitespace(buffer.charAt(start))) start++;
                        int end = start;
                        while (end < buffer.length() && !Character.isWhitespace(buffer.charAt(end))) end++;
                        boolean known = CommandHelp.names().contains(buffer.substring(start, end));
                        return new AttributedStringBuilder().append(buffer.substring(0, start))
                                .style(AttributedStyle.BOLD.foreground(known ? AttributedStyle.CYAN : AttributedStyle.RED))
                                .append(buffer.substring(start, end)).style(AttributedStyle.DEFAULT)
                                .append(buffer.substring(end)).toAttributedString();
                    }
                }).build();
        // History stays in memory for this session; student identities are not written to a history file.
        reader.setOpt(LineReader.Option.DISABLE_EVENT_EXPANSION);
    }

    @Override public void welcome() {
        terminal.writer().println(styled("GRADEBOOK  /  CS 410", AttributedStyle.BOLD.foreground(AttributedStyle.CYAN)));
        terminal.writer().println("Type help for commands. Tab completes; Up/Down recalls history.");
        terminal.writer().println("Ctrl-C clears the line; Ctrl-D exits.\n");
        terminal.flush();
    }

    @Override public String readLine(String prompt) {
        while (true) {
            try {
                return reader.readLine(styled(prompt, AttributedStyle.BOLD.foreground(AttributedStyle.CYAN)));
            } catch (UserInterruptException interrupted) {
                // Cancel only the current input, leaving the selection and connection intact.
            } catch (EndOfFileException finished) {
                return null;
            }
        }
    }

    private String styled(String text, AttributedStyle style) {
        return color ? new AttributedString(text, style).toAnsi(terminal) : text;
    }

    @Override public void close() throws IOException {
        terminal.close();
    }
}
