import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.math.BigDecimal;

public class GradeTable {
    private final Connection connection;

    // Share the connection used by the enrollment table class and transaction service
    public GradeTable(Connection connection) {
        this.connection = connection;
    }

    /**
     * Returns the maximum points of an assignment
     * 
     * @param key - the designated class with (courseNumber, sectionNumber, term), which is the primary key in this case
     * @param assignment - the assignment name in which the grade is being retrieved
     * @return the points on the designated assignment or null if the row doesn't exist
     * @throws SQLException
     * 
     * Note: method better explained for JavaDocs with Kiro AI
     */
    public BigDecimal assignmentPoints(ClassKey key, String assignment) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            SELECT pValue FROM Assignments 
            WHERE courseNumber = ? AND sectionNumber = ? AND term = ? AND name = ? FOR SHARE""")) {
                key.bind(statement); //key.bind
                statement.setString(4, assignment); //indexParameter is 4 because assignment is the fourth placeholder
            
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) return null;
                    return rows.getBigDecimal(1);
                }
        }
    }

    /**
     * Returns the studentID of a student with a given username who is enrolled
     * in a given class
     * 
     * @param key - the designated class the student is enrolled in with 
     *              (courseNumber, sectionNumber, term), which is the primary key
     * @param username - the student's username
     * @return the student's ID or null if the student is not enrolled in the 
     *         current class
     * @throws SQLException
     * 
     * Note: method better explained for JavaDocs with Kiro AI
     */
    public Integer enrolledStudentID(ClassKey key, String username) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            SELECT s.studentID FROM Students s
            JOIN Enrolled e ON e.studentID = s.studentID
            WHERE e.courseNumber = ? AND e.sectionNumber = ? AND e.term = ? AND s.username = ? FOR SHARE""")) {
                key.bind(statement);
                statement.setString(4, username);

                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) return null;
                    return rows.getInt(1);
                }
            }
    }

    /**
     * Update or insert a grade on an assignment for a student
     * 
     * @param key - the designated class with (courseNumber, sectionNumber, term),
     *              which is the primary key
     * @param studentID - a student's studentID
     * @param assignment - the name of an assignment
     * @param points - the points awarded to the assignment
     * @return true if a grade was updated and false if a grade was freshly inserted
     * @throws SQLException
     * 
     * Note: method better explained for JavaDocs with Kiro AI
     */
    public boolean upsert(ClassKey key, int studentID, String assignment, BigDecimal points) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            INSERT INTO Grades (courseNumber, sectionNumber, term, studentID, assignmentName, points)
            VALUES (?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE points = VALUES(points)""")) {
                key.bind(statement);
                statement.setInt(4, studentID);
                statement.setString(5, assignment);
                statement.setBigDecimal(6, points);

                return statement.executeUpdate() != 1;
            }
    }
}


