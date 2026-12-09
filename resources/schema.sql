-- Active: 1794529419243@@127.0.0.1@3306@university

CREATE DATABASE IF NOT EXISTS university;
USE university;


-- D4: store student identity independently of class enrollment.
CREATE TABLE Students (
    studentID INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    username VARCHAR(50) NOT NULL,
    lastName VARCHAR(100)
);

-- D1: the composite primary key identifies a unique course/section/term.
CREATE TABLE Classes (
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,
    description VARCHAR(255) NOT NULL,

    PRIMARY KEY (courseNumber, sectionNumber, term)
);

-- D2: category names are unique within a class; store each category weight.
CREATE TABLE Categories (
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    weight DECIMAL(5,2) NOT NULL,

    PRIMARY KEY (courseNumber, sectionNumber, term, name),

    FOREIGN KEY (courseNumber, sectionNumber, term)
        REFERENCES Classes(courseNumber, sectionNumber, term)
        ON DELETE RESTRICT ON UPDATE RESTRICT
);

-- D3: assignment names are unique within a class; the category key keeps ownership in that class.
CREATE TABLE Assignments (
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NOT NULL,
    pValue DECIMAL(8,2) NOT NULL,
    categoryName VARCHAR(100) NOT NULL,

    PRIMARY KEY (courseNumber, sectionNumber, term, name),

    FOREIGN KEY (courseNumber, sectionNumber, term)
        REFERENCES Classes(courseNumber, sectionNumber, term)
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    FOREIGN KEY (courseNumber, sectionNumber, term, categoryName)
        REFERENCES Categories(courseNumber, sectionNumber, term, name)
        ON DELETE RESTRICT ON UPDATE RESTRICT
);

-- D5: each student/class pair occurs at most once; this key is also referenced for D7.
CREATE TABLE Enrolled (
    studentID INT NOT NULL,
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,

    PRIMARY KEY (studentID, courseNumber, sectionNumber, term),

    FOREIGN KEY (studentID)
        REFERENCES Students(studentID)
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    FOREIGN KEY (courseNumber, sectionNumber, term)
        REFERENCES Classes(courseNumber, sectionNumber, term)
        ON DELETE RESTRICT ON UPDATE RESTRICT
);

-- D6: one score per student/assignment; no Grades row means ungraded, unlike a score of zero.
-- D7: both composite foreign keys below share the same class columns.
CREATE TABLE Grades (
    studentID INT NOT NULL,
    courseNumber VARCHAR(20) NOT NULL,
    sectionNumber INT NOT NULL,
    term VARCHAR(30) NOT NULL,
    assignmentName VARCHAR(100) NOT NULL,
    points DECIMAL(8,2) NOT NULL,

    PRIMARY KEY (
        studentID,
        courseNumber,
        sectionNumber,
        term,
        assignmentName
    ),

    FOREIGN KEY (studentID)
        REFERENCES Students(studentID)
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    -- D7: the assignment must belong to the class recorded on this grade.
    FOREIGN KEY (
        courseNumber,
        sectionNumber,
        term,
        assignmentName
    )
        REFERENCES Assignments(
            courseNumber,
            sectionNumber,
            term,
            name
        )
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    -- D7: the student must be enrolled in that exact same class.
    FOREIGN KEY (
        studentID,
        courseNumber,
        sectionNumber,
        term
    )
        REFERENCES Enrolled(
            studentID,
            courseNumber,
            sectionNumber,
            term
        )
        ON DELETE RESTRICT ON UPDATE RESTRICT
);

CREATE INDEX idx_students_name ON Students (name, studentID);

CREATE INDEX idx_classes_term ON Classes (term, courseNumber, sectionNumber);
