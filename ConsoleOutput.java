import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Formats transient query results as aligned console tables without calculating academic figures. */
public class ConsoleOutput {
    // D1: display the full class listing, including SQL-computed enrollment counts.
    public static void classes(ResultSet rows) throws SQLException {
        rows(rows);
    }

    // D1: display a selected class with the enrollment count returned by SQL.
    public static void selectedClass(ClassRepository.ClassInfo info) {
        ClassKey key = info.key();
        table(new String[] {"course", "term", "section", "description", "enrolled"},
                List.<String[]>of(new String[] {key.course(), key.term(), Integer.toString(key.section()),
                        info.description(), Long.toString(info.enrolled())}));
    }

    // Read display strings only; repositories close the live results after this callback returns.
    public static void rows(ResultSet rows) throws SQLException {
        formatRows(rows, false);
    }

    // Round report DECIMAL cells only at display; distinguish ungraded assignment scores from zero.
    public static void gradeReport(ResultSet rows) throws SQLException {
        formatRows(rows, true);
    }

    // Collect only transient display cells; grade sums, fractions, and weight rescaling stay in SQL.
    private static void formatRows(ResultSet rows, boolean report) throws SQLException {
        int count = rows.getMetaData().getColumnCount();
        String[] headings = new String[count];
        int rowType = 0;
        for (int i = 0; i < count; i++) {
            headings[i] = rows.getMetaData().getColumnLabel(i + 1);
            if (headings[i].equals("row_type")) rowType = i + 1;
        }
        List<String[]> display = new ArrayList<>();
        while (rows.next()) {
            String[] cells = new String[count];
            boolean assignment = rowType > 0 && "assignment".equals(rows.getString(rowType));
            for (int i = 0; i < count; i++) {
                Object value = rows.getObject(i + 1);
                cells[i] = value == null
                        ? (report && assignment && headings[i].equals("grade") ? "ungraded" : "n/a")
                        : report && value instanceof BigDecimal number
                        ? number.setScale(2, RoundingMode.HALF_UP).toPlainString()
                        : value.toString().replaceAll("[\\p{Cntrl}]", " ");
            }
            display.add(cells);
        }
        table(headings, display);
    }

    // Measure formatted cell widths and print a table; no domain state is retained afterward.
    private static void table(String[] headings, List<String[]> display) {
        int[] widths = new int[headings.length];
        for (int i = 0; i < headings.length; i++) widths[i] = headings[i].length();
        for (String[] cells : display) {
            for (int i = 0; i < cells.length; i++) widths[i] = Math.max(widths[i], cells[i].length());
        }
        row(headings, widths);
        for (String[] cells : display) row(cells, widths);
        if (display.isEmpty()) System.out.println("(none)");
    }

    // Print one row using widths derived from the headers and display cells.
    private static void row(String[] cells, int[] widths) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) System.out.print(" | ");
            System.out.printf("%-" + widths[i] + "s", cells[i]);
        }
        System.out.println();
    }
}
