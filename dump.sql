-- MySQL dump 10.13  Distrib 8.4.13, for Linux (aarch64)
--
-- Host: localhost    Database: university
-- ------------------------------------------------------
-- Server version	8.4.13

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Current Database: `university`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `university` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `university`;

--
-- Table structure for table `Assignments`
--

DROP TABLE IF EXISTS `Assignments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `Assignments` (
  `courseNumber` varchar(20) NOT NULL,
  `sectionNumber` int NOT NULL,
  `term` varchar(30) NOT NULL,
  `name` varchar(100) NOT NULL,
  `description` varchar(255) NOT NULL,
  `pValue` decimal(8,2) NOT NULL,
  `categoryName` varchar(100) NOT NULL,
  PRIMARY KEY (`courseNumber`,`sectionNumber`,`term`,`name`),
  KEY `courseNumber` (`courseNumber`,`sectionNumber`,`term`,`categoryName`),
  CONSTRAINT `Assignments_ibfk_1` FOREIGN KEY (`courseNumber`, `sectionNumber`, `term`) REFERENCES `Classes` (`courseNumber`, `sectionNumber`, `term`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `Assignments_ibfk_2` FOREIGN KEY (`courseNumber`, `sectionNumber`, `term`, `categoryName`) REFERENCES `Categories` (`courseNumber`, `sectionNumber`, `term`, `name`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `Assignments`
--

LOCK TABLES `Assignments` WRITE;
/*!40000 ALTER TABLE `Assignments` DISABLE KEYS */;
INSERT INTO `Assignments` VALUES ('CS310',1,'Fa26','Midterm','Data structures and algorithm analysis examination.',100.00,'Exams'),('CS310',1,'Fa26','PA 1 - Linked Lists','Implement and test a generic linked list.',100.00,'Programming'),('CS310',1,'Fa26','PA 2 - Search Trees','Implement balanced search tree operations.',100.00,'Programming'),('CS310',1,'Fa26','Quiz 1 - Complexity','Analyze time and space complexity.',20.00,'Quizzes'),('CS350',1,'Sp26','Final Exam','Cumulative software engineering examination.',100.00,'Exams'),('CS350',1,'Sp26','HW 1 - Requirements','Write user stories and acceptance criteria.',100.00,'Homework'),('CS350',1,'Sp26','HW 2 - Architecture','Compare software architectures and document a design.',100.00,'Homework'),('CS350',1,'Sp26','Team Application','Build and test a team scheduling application.',200.00,'Project'),('CS410',1,'Fa26','Final Exam','Scheduled cumulative final; no grades recorded yet.',100.00,'Final'),('CS410',1,'Fa26','HW 1 - ER Modeling','Design an ER diagram for a campus library.',50.00,'Homework'),('CS410',1,'Fa26','HW 2 - Relational Algebra','Express selection, projection, and join queries.',50.00,'Homework'),('CS410',1,'Fa26','HW 3 - Normalization','Find functional dependencies and decompose to BCNF.',100.00,'Homework'),('CS410',1,'Fa26','Lab 1 - SQL Queries','Practice joins, grouping, and aggregate functions.',25.00,'Labs'),('CS410',1,'Fa26','Lab 2 - Transactions','Explore isolation levels and concurrent updates.',25.00,'Labs'),('CS410',1,'Fa26','Midterm','Relational design and SQL examination.',100.00,'Exams'),('CS410',1,'Fa26','Project 1 - Schema Design','Create the gradebook schema with keys and constraints.',100.00,'Project'),('CS410',1,'Fa26','Project 2 - Gradebook Application','Implement the Java CLI and SQL grade reports.',150.00,'Project');
/*!40000 ALTER TABLE `Assignments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `Categories`
--

DROP TABLE IF EXISTS `Categories`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `Categories` (
  `courseNumber` varchar(20) NOT NULL,
  `sectionNumber` int NOT NULL,
  `term` varchar(30) NOT NULL,
  `name` varchar(100) NOT NULL,
  `weight` decimal(5,2) NOT NULL,
  PRIMARY KEY (`courseNumber`,`sectionNumber`,`term`,`name`),
  CONSTRAINT `Categories_ibfk_1` FOREIGN KEY (`courseNumber`, `sectionNumber`, `term`) REFERENCES `Classes` (`courseNumber`, `sectionNumber`, `term`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `Categories`
--

LOCK TABLES `Categories` WRITE;
/*!40000 ALTER TABLE `Categories` DISABLE KEYS */;
INSERT INTO `Categories` VALUES ('CS310',1,'Fa26','Exams',30.00),('CS310',1,'Fa26','Programming',50.00),('CS310',1,'Fa26','Quizzes',20.00),('CS350',1,'Sp26','Exams',30.00),('CS350',1,'Sp26','Homework',30.00),('CS350',1,'Sp26','Project',40.00),('CS410',1,'Fa26','Exams',20.00),('CS410',1,'Fa26','Final',10.00),('CS410',1,'Fa26','Homework',25.00),('CS410',1,'Fa26','Labs',15.00),('CS410',1,'Fa26','Participation',5.00),('CS410',1,'Fa26','Project',30.00);
/*!40000 ALTER TABLE `Categories` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `Classes`
--

DROP TABLE IF EXISTS `Classes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `Classes` (
  `courseNumber` varchar(20) NOT NULL,
  `sectionNumber` int NOT NULL,
  `term` varchar(30) NOT NULL,
  `description` varchar(255) NOT NULL,
  PRIMARY KEY (`courseNumber`,`sectionNumber`,`term`),
  KEY `idx_classes_term` (`term`,`courseNumber`,`sectionNumber`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `Classes`
--

LOCK TABLES `Classes` WRITE;
/*!40000 ALTER TABLE `Classes` DISABLE KEYS */;
INSERT INTO `Classes` VALUES ('CS310',1,'Fa26','Data Structures and Algorithms'),('CS350',1,'Sp26','Software Engineering'),('CS410',1,'Fa26','Databases: relational design, SQL, and transaction processing');
/*!40000 ALTER TABLE `Classes` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `Enrolled`
--

DROP TABLE IF EXISTS `Enrolled`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `Enrolled` (
  `studentID` int NOT NULL,
  `courseNumber` varchar(20) NOT NULL,
  `sectionNumber` int NOT NULL,
  `term` varchar(30) NOT NULL,
  PRIMARY KEY (`studentID`,`courseNumber`,`sectionNumber`,`term`),
  KEY `courseNumber` (`courseNumber`,`sectionNumber`,`term`),
  CONSTRAINT `Enrolled_ibfk_1` FOREIGN KEY (`studentID`) REFERENCES `Students` (`studentID`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `Enrolled_ibfk_2` FOREIGN KEY (`courseNumber`, `sectionNumber`, `term`) REFERENCES `Classes` (`courseNumber`, `sectionNumber`, `term`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `Enrolled`
--

LOCK TABLES `Enrolled` WRITE;
/*!40000 ALTER TABLE `Enrolled` DISABLE KEYS */;
INSERT INTO `Enrolled` VALUES (2601001,'CS310',1,'Fa26'),(2601002,'CS310',1,'Fa26'),(2601003,'CS310',1,'Fa26'),(2601004,'CS310',1,'Fa26'),(2601005,'CS310',1,'Fa26'),(2601006,'CS310',1,'Fa26'),(2601007,'CS310',1,'Fa26'),(2601008,'CS310',1,'Fa26'),(2601004,'CS350',1,'Sp26'),(2601005,'CS350',1,'Sp26'),(2601006,'CS350',1,'Sp26'),(2601007,'CS350',1,'Sp26'),(2601008,'CS350',1,'Sp26'),(2601009,'CS350',1,'Sp26'),(2601010,'CS350',1,'Sp26'),(2601001,'CS410',1,'Fa26'),(2601002,'CS410',1,'Fa26'),(2601003,'CS410',1,'Fa26'),(2601004,'CS410',1,'Fa26'),(2601005,'CS410',1,'Fa26'),(2601006,'CS410',1,'Fa26'),(2601007,'CS410',1,'Fa26'),(2601008,'CS410',1,'Fa26'),(2601009,'CS410',1,'Fa26'),(2601010,'CS410',1,'Fa26'),(2601011,'CS410',1,'Fa26'),(2601012,'CS410',1,'Fa26');
/*!40000 ALTER TABLE `Enrolled` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `Grades`
--

DROP TABLE IF EXISTS `Grades`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `Grades` (
  `studentID` int NOT NULL,
  `courseNumber` varchar(20) NOT NULL,
  `sectionNumber` int NOT NULL,
  `term` varchar(30) NOT NULL,
  `assignmentName` varchar(100) NOT NULL,
  `points` decimal(8,2) NOT NULL,
  PRIMARY KEY (`studentID`,`courseNumber`,`sectionNumber`,`term`,`assignmentName`),
  KEY `courseNumber` (`courseNumber`,`sectionNumber`,`term`,`assignmentName`),
  CONSTRAINT `Grades_ibfk_1` FOREIGN KEY (`studentID`) REFERENCES `Students` (`studentID`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `Grades_ibfk_2` FOREIGN KEY (`courseNumber`, `sectionNumber`, `term`, `assignmentName`) REFERENCES `Assignments` (`courseNumber`, `sectionNumber`, `term`, `name`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `Grades_ibfk_3` FOREIGN KEY (`studentID`, `courseNumber`, `sectionNumber`, `term`) REFERENCES `Enrolled` (`studentID`, `courseNumber`, `sectionNumber`, `term`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `Grades`
--

LOCK TABLES `Grades` WRITE;
/*!40000 ALTER TABLE `Grades` DISABLE KEYS */;
INSERT INTO `Grades` VALUES (2601001,'CS310',1,'Fa26','Midterm',98.00),(2601001,'CS310',1,'Fa26','PA 1 - Linked Lists',92.00),(2601001,'CS310',1,'Fa26','PA 2 - Search Trees',97.00),(2601001,'CS310',1,'Fa26','Quiz 1 - Complexity',18.60),(2601001,'CS410',1,'Fa26','HW 1 - ER Modeling',46.00),(2601001,'CS410',1,'Fa26','HW 2 - Relational Algebra',48.50),(2601001,'CS410',1,'Fa26','HW 3 - Normalization',93.00),(2601001,'CS410',1,'Fa26','Lab 1 - SQL Queries',24.50),(2601001,'CS410',1,'Fa26','Lab 2 - Transactions',23.50),(2601001,'CS410',1,'Fa26','Midterm',100.00),(2601001,'CS410',1,'Fa26','Project 1 - Schema Design',99.00),(2601001,'CS410',1,'Fa26','Project 2 - Gradebook Application',142.50),(2601002,'CS310',1,'Fa26','Midterm',80.00),(2601002,'CS310',1,'Fa26','PA 1 - Linked Lists',83.00),(2601002,'CS310',1,'Fa26','PA 2 - Search Trees',88.00),(2601002,'CS310',1,'Fa26','Quiz 1 - Complexity',16.80),(2601002,'CS410',1,'Fa26','HW 1 - ER Modeling',41.50),(2601002,'CS410',1,'Fa26','HW 2 - Relational Algebra',44.00),(2601002,'CS410',1,'Fa26','Lab 1 - SQL Queries',20.00),(2601002,'CS410',1,'Fa26','Lab 2 - Transactions',21.25),(2601002,'CS410',1,'Fa26','Midterm',82.00),(2601002,'CS410',1,'Fa26','Project 1 - Schema Design',81.00),(2601003,'CS310',1,'Fa26','Midterm',90.00),(2601003,'CS310',1,'Fa26','PA 1 - Linked Lists',93.00),(2601003,'CS310',1,'Fa26','PA 2 - Search Trees',89.00),(2601003,'CS310',1,'Fa26','Quiz 1 - Complexity',18.80),(2601003,'CS410',1,'Fa26','HW 1 - ER Modeling',46.50),(2601003,'CS410',1,'Fa26','HW 2 - Relational Algebra',44.50),(2601003,'CS410',1,'Fa26','HW 3 - Normalization',94.00),(2601003,'CS410',1,'Fa26','Lab 1 - SQL Queries',22.50),(2601003,'CS410',1,'Fa26','Lab 2 - Transactions',23.75),(2601003,'CS410',1,'Fa26','Midterm',92.00),(2601003,'CS410',1,'Fa26','Project 1 - Schema Design',91.00),(2601003,'CS410',1,'Fa26','Project 2 - Gradebook Application',130.50),(2601004,'CS310',1,'Fa26','Midterm',74.00),(2601004,'CS310',1,'Fa26','PA 1 - Linked Lists',68.00),(2601004,'CS310',1,'Fa26','PA 2 - Search Trees',73.00),(2601004,'CS310',1,'Fa26','Quiz 1 - Complexity',13.80),(2601004,'CS350',1,'Sp26','Final Exam',74.00),(2601004,'CS350',1,'Sp26','HW 1 - Requirements',68.00),(2601004,'CS350',1,'Sp26','HW 2 - Architecture',73.00),(2601004,'CS350',1,'Sp26','Team Application',138.00),(2601004,'CS410',1,'Fa26','HW 1 - ER Modeling',34.00),(2601004,'CS410',1,'Fa26','HW 2 - Relational Algebra',36.50),(2601004,'CS410',1,'Fa26','HW 3 - Normalization',69.00),(2601004,'CS410',1,'Fa26','Lab 1 - SQL Queries',18.50),(2601004,'CS410',1,'Fa26','Lab 2 - Transactions',17.50),(2601004,'CS410',1,'Fa26','Midterm',76.00),(2601004,'CS410',1,'Fa26','Project 1 - Schema Design',75.00),(2601005,'CS310',1,'Fa26','Midterm',83.00),(2601005,'CS310',1,'Fa26','PA 1 - Linked Lists',86.00),(2601005,'CS310',1,'Fa26','PA 2 - Search Trees',91.00),(2601005,'CS310',1,'Fa26','Quiz 1 - Complexity',17.40),(2601005,'CS350',1,'Sp26','Final Exam',83.00),(2601005,'CS350',1,'Sp26','HW 1 - Requirements',86.00),(2601005,'CS350',1,'Sp26','HW 2 - Architecture',91.00),(2601005,'CS350',1,'Sp26','Team Application',174.00),(2601005,'CS410',1,'Fa26','HW 1 - ER Modeling',43.00),(2601005,'CS410',1,'Fa26','HW 2 - Relational Algebra',45.50),(2601005,'CS410',1,'Fa26','HW 3 - Normalization',87.00),(2601005,'CS410',1,'Fa26','Lab 1 - SQL Queries',20.75),(2601005,'CS410',1,'Fa26','Lab 2 - Transactions',22.00),(2601005,'CS410',1,'Fa26','Midterm',85.00),(2601005,'CS410',1,'Fa26','Project 1 - Schema Design',84.00),(2601006,'CS310',1,'Fa26','Midterm',60.00),(2601006,'CS310',1,'Fa26','PA 1 - Linked Lists',63.00),(2601006,'CS310',1,'Fa26','PA 2 - Search Trees',59.00),(2601006,'CS310',1,'Fa26','Quiz 1 - Complexity',12.80),(2601006,'CS350',1,'Sp26','Final Exam',60.00),(2601006,'CS350',1,'Sp26','HW 1 - Requirements',63.00),(2601006,'CS350',1,'Sp26','HW 2 - Architecture',59.00),(2601006,'CS350',1,'Sp26','Team Application',128.00),(2601006,'CS410',1,'Fa26','HW 1 - ER Modeling',31.50),(2601006,'CS410',1,'Fa26','HW 2 - Relational Algebra',0.00),(2601006,'CS410',1,'Fa26','HW 3 - Normalization',64.00),(2601006,'CS410',1,'Fa26','Lab 1 - SQL Queries',15.00),(2601006,'CS410',1,'Fa26','Midterm',62.00),(2601006,'CS410',1,'Fa26','Project 1 - Schema Design',61.00),(2601007,'CS310',1,'Fa26','Midterm',96.00),(2601007,'CS310',1,'Fa26','PA 1 - Linked Lists',90.00),(2601007,'CS310',1,'Fa26','PA 2 - Search Trees',95.00),(2601007,'CS310',1,'Fa26','Quiz 1 - Complexity',18.20),(2601007,'CS350',1,'Sp26','Final Exam',96.00),(2601007,'CS350',1,'Sp26','HW 1 - Requirements',90.00),(2601007,'CS350',1,'Sp26','HW 2 - Architecture',95.00),(2601007,'CS350',1,'Sp26','Team Application',182.00),(2601007,'CS410',1,'Fa26','HW 1 - ER Modeling',45.00),(2601007,'CS410',1,'Fa26','HW 2 - Relational Algebra',47.50),(2601007,'CS410',1,'Fa26','HW 3 - Normalization',91.00),(2601007,'CS410',1,'Fa26','Lab 1 - SQL Queries',24.00),(2601007,'CS410',1,'Fa26','Lab 2 - Transactions',23.00),(2601007,'CS410',1,'Fa26','Midterm',98.00),(2601007,'CS410',1,'Fa26','Project 1 - Schema Design',97.00),(2601008,'CS310',1,'Fa26','Midterm',74.00),(2601008,'CS310',1,'Fa26','PA 1 - Linked Lists',77.00),(2601008,'CS310',1,'Fa26','PA 2 - Search Trees',82.00),(2601008,'CS310',1,'Fa26','Quiz 1 - Complexity',15.60),(2601008,'CS350',1,'Sp26','Final Exam',74.00),(2601008,'CS350',1,'Sp26','HW 1 - Requirements',77.00),(2601008,'CS350',1,'Sp26','HW 2 - Architecture',82.00),(2601008,'CS350',1,'Sp26','Team Application',156.00),(2601008,'CS410',1,'Fa26','HW 1 - ER Modeling',38.50),(2601008,'CS410',1,'Fa26','HW 2 - Relational Algebra',41.00),(2601008,'CS410',1,'Fa26','HW 3 - Normalization',78.00),(2601008,'CS410',1,'Fa26','Lab 1 - SQL Queries',18.50),(2601008,'CS410',1,'Fa26','Lab 2 - Transactions',19.75),(2601008,'CS410',1,'Fa26','Midterm',76.00),(2601008,'CS410',1,'Fa26','Project 1 - Schema Design',75.00),(2601009,'CS350',1,'Sp26','Final Exam',67.00),(2601009,'CS350',1,'Sp26','HW 1 - Requirements',70.00),(2601009,'CS350',1,'Sp26','HW 2 - Architecture',66.00),(2601009,'CS350',1,'Sp26','Team Application',142.00),(2601009,'CS410',1,'Fa26','HW 1 - ER Modeling',35.00),(2601009,'CS410',1,'Fa26','HW 3 - Normalization',71.00),(2601009,'CS410',1,'Fa26','Lab 1 - SQL Queries',16.75),(2601009,'CS410',1,'Fa26','Lab 2 - Transactions',18.00),(2601009,'CS410',1,'Fa26','Midterm',69.00),(2601010,'CS350',1,'Sp26','Final Exam',91.00),(2601010,'CS350',1,'Sp26','HW 1 - Requirements',85.00),(2601010,'CS350',1,'Sp26','HW 2 - Architecture',90.00),(2601010,'CS350',1,'Sp26','Team Application',172.00),(2601010,'CS410',1,'Fa26','HW 1 - ER Modeling',42.50),(2601010,'CS410',1,'Fa26','HW 2 - Relational Algebra',45.00),(2601010,'CS410',1,'Fa26','HW 3 - Normalization',86.00),(2601010,'CS410',1,'Fa26','Lab 1 - SQL Queries',22.75),(2601010,'CS410',1,'Fa26','Lab 2 - Transactions',21.75),(2601010,'CS410',1,'Fa26','Midterm',93.00),(2601010,'CS410',1,'Fa26','Project 1 - Schema Design',92.00),(2601011,'CS410',1,'Fa26','HW 1 - ER Modeling',40.00),(2601011,'CS410',1,'Fa26','HW 2 - Relational Algebra',42.50),(2601011,'CS410',1,'Fa26','HW 3 - Normalization',81.00),(2601011,'CS410',1,'Fa26','Lab 1 - SQL Queries',19.25),(2601011,'CS410',1,'Fa26','Lab 2 - Transactions',20.50),(2601011,'CS410',1,'Fa26','Midterm',79.00),(2601011,'CS410',1,'Fa26','Project 1 - Schema Design',78.00);
/*!40000 ALTER TABLE `Grades` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `Students`
--

DROP TABLE IF EXISTS `Students`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `Students` (
  `studentID` int NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL,
  `username` varchar(50) NOT NULL,
  `lastName` varchar(100) DEFAULT NULL,
  PRIMARY KEY (`studentID`),
  KEY `idx_students_name` (`name`,`studentID`)
) ENGINE=InnoDB AUTO_INCREMENT=2601013 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `Students`
--

LOCK TABLES `Students` WRITE;
/*!40000 ALTER TABLE `Students` DISABLE KEYS */;
INSERT INTO `Students` VALUES (2601001,'Maya Chen','mchen','Chen'),(2601002,'Jordan Brooks','jbrooks','Brooks'),(2601003,'Sofia Alvarez','salvarez','Alvarez'),(2601004,'Ethan Patel','epatel','Patel'),(2601005,'Amara Okafor','aokafor','Okafor'),(2601006,'Noah Williams','nwilliams','Williams'),(2601007,'Isabella de la Cruz','idelacruz','de la Cruz'),(2601008,'Lucas Nguyen','lnguyen','Nguyen'),(2601009,'Avery Thompson','athompson','Thompson'),(2601010,'Zoe Martin','zmartin','Martin'),(2601011,'Liam O\'Connor','loconnor','O\'Connor'),(2601012,'Harper Davis','hdavis','Davis');
/*!40000 ALTER TABLE `Students` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Temporary view structure for view `category_scores`
--

DROP TABLE IF EXISTS `category_scores`;
/*!50001 DROP VIEW IF EXISTS `category_scores`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `category_scores` AS SELECT
 1 AS `studentID`,
 1 AS `courseNumber`,
 1 AS `sectionNumber`,
 1 AS `term`,
 1 AS `categoryName`,
 1 AS `weight`,
 1 AS `possible`,
 1 AS `attempted`,
 1 AS `earned`*/;
SET character_set_client = @saved_cs_client;

--
-- Temporary view structure for view `student_grade_report`
--

DROP TABLE IF EXISTS `student_grade_report`;
/*!50001 DROP VIEW IF EXISTS `student_grade_report`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `student_grade_report` AS SELECT
 1 AS `studentID`,
 1 AS `courseNumber`,
 1 AS `sectionNumber`,
 1 AS `term`,
 1 AS `username`,
 1 AS `final_row`,
 1 AS `category`,
 1 AS `row_order`,
 1 AS `row_type`,
 1 AS `assignment`,
 1 AS `max_points`,
 1 AS `grade`,
 1 AS `earned`,
 1 AS `possible`,
 1 AS `attempted`,
 1 AS `weight`,
 1 AS `total_grade`,
 1 AS `attempted_grade`*/;
SET character_set_client = @saved_cs_client;

--
-- Temporary view structure for view `student_scores`
--

DROP TABLE IF EXISTS `student_scores`;
/*!50001 DROP VIEW IF EXISTS `student_scores`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `student_scores` AS SELECT
 1 AS `studentID`,
 1 AS `courseNumber`,
 1 AS `sectionNumber`,
 1 AS `term`,
 1 AS `total_grade`,
 1 AS `attempted_grade`*/;
SET character_set_client = @saved_cs_client;

--
-- Current Database: `university`
--

USE `university`;

--
-- Final view structure for view `category_scores`
--

/*!50001 DROP VIEW IF EXISTS `category_scores`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = latin1 */;
/*!50001 SET character_set_results     = latin1 */;
/*!50001 SET collation_connection      = latin1_swedish_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `category_scores` AS select `e`.`studentID` AS `studentID`,`e`.`courseNumber` AS `courseNumber`,`e`.`sectionNumber` AS `sectionNumber`,`e`.`term` AS `term`,`c`.`name` AS `categoryName`,`c`.`weight` AS `weight`,coalesce(sum(`a`.`pValue`),0) AS `possible`,coalesce(sum((case when (`g`.`points` is not null) then `a`.`pValue` else 0 end)),0) AS `attempted`,coalesce(sum(`g`.`points`),0) AS `earned` from (((`Enrolled` `e` join `Categories` `c` on(((`c`.`courseNumber` = `e`.`courseNumber`) and (`c`.`sectionNumber` = `e`.`sectionNumber`) and (`c`.`term` = `e`.`term`)))) left join `Assignments` `a` on(((`a`.`courseNumber` = `c`.`courseNumber`) and (`a`.`sectionNumber` = `c`.`sectionNumber`) and (`a`.`term` = `c`.`term`) and (`a`.`categoryName` = `c`.`name`)))) left join `Grades` `g` on(((`g`.`studentID` = `e`.`studentID`) and (`g`.`courseNumber` = `a`.`courseNumber`) and (`g`.`sectionNumber` = `a`.`sectionNumber`) and (`g`.`term` = `a`.`term`) and (`g`.`assignmentName` = `a`.`name`)))) group by `e`.`studentID`,`e`.`courseNumber`,`e`.`sectionNumber`,`e`.`term`,`c`.`name`,`c`.`weight` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;

--
-- Final view structure for view `student_grade_report`
--

/*!50001 DROP VIEW IF EXISTS `student_grade_report`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = latin1 */;
/*!50001 SET character_set_results     = latin1 */;
/*!50001 SET collation_connection      = latin1_swedish_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `student_grade_report` AS with `selected` as (select `r`.`studentID` AS `studentID`,`r`.`courseNumber` AS `courseNumber`,`r`.`sectionNumber` AS `sectionNumber`,`r`.`term` AS `term`,`r`.`total_grade` AS `total_grade`,`r`.`attempted_grade` AS `attempted_grade`,`s`.`username` AS `username`,count(0) OVER (PARTITION BY `r`.`courseNumber`,`r`.`sectionNumber`,`r`.`term`,`s`.`username` )  AS `username_matches` from (`student_scores` `r` join `Students` `s` on((`r`.`studentID` = `s`.`studentID`)))), `categories` as (select `c`.`studentID` AS `studentID`,`c`.`courseNumber` AS `courseNumber`,`c`.`sectionNumber` AS `sectionNumber`,`c`.`term` AS `term`,`c`.`categoryName` AS `categoryName`,`c`.`weight` AS `weight`,`c`.`possible` AS `possible`,`c`.`attempted` AS `attempted`,`c`.`earned` AS `earned`,`s`.`username` AS `username` from (`category_scores` `c` join `selected` `s` on(((`c`.`studentID` = `s`.`studentID`) and (`c`.`courseNumber` = `s`.`courseNumber`) and (`c`.`sectionNumber` = `s`.`sectionNumber`) and (`c`.`term` = `s`.`term`)))) where (`s`.`username_matches` = 1)) select `c`.`studentID` AS `studentID`,`c`.`courseNumber` AS `courseNumber`,`c`.`sectionNumber` AS `sectionNumber`,`c`.`term` AS `term`,`c`.`username` AS `username`,0 AS `final_row`,`c`.`categoryName` AS `category`,0 AS `row_order`,'assignment' AS `row_type`,`a`.`name` AS `assignment`,`a`.`pValue` AS `max_points`,`g`.`points` AS `grade`,NULL AS `earned`,NULL AS `possible`,NULL AS `attempted`,NULL AS `weight`,NULL AS `total_grade`,NULL AS `attempted_grade` from ((`categories` `c` join `Assignments` `a` on(((`a`.`courseNumber` = `c`.`courseNumber`) and (`a`.`sectionNumber` = `c`.`sectionNumber`) and (`a`.`term` = `c`.`term`) and (`a`.`categoryName` = `c`.`categoryName`)))) left join `Grades` `g` on(((`g`.`studentID` = `c`.`studentID`) and (`g`.`courseNumber` = `a`.`courseNumber`) and (`g`.`sectionNumber` = `a`.`sectionNumber`) and (`g`.`term` = `a`.`term`) and (`g`.`assignmentName` = `a`.`name`)))) union all select `categories`.`studentID` AS `studentID`,`categories`.`courseNumber` AS `courseNumber`,`categories`.`sectionNumber` AS `sectionNumber`,`categories`.`term` AS `term`,`categories`.`username` AS `username`,0 AS `0`,`categories`.`categoryName` AS `categoryName`,1 AS `1`,'subtotal' AS `subtotal`,NULL AS `NULL`,NULL AS `NULL`,NULL AS `NULL`,`categories`.`earned` AS `earned`,`categories`.`possible` AS `possible`,`categories`.`attempted` AS `attempted`,`categories`.`weight` AS `weight`,NULL AS `NULL`,NULL AS `NULL` from `categories` union all select `selected`.`studentID` AS `studentID`,`selected`.`courseNumber` AS `courseNumber`,`selected`.`sectionNumber` AS `sectionNumber`,`selected`.`term` AS `term`,`selected`.`username` AS `username`,1 AS `1`,NULL AS `NULL`,2 AS `2`,'overall' AS `overall`,NULL AS `NULL`,NULL AS `NULL`,NULL AS `NULL`,NULL AS `NULL`,NULL AS `NULL`,NULL AS `NULL`,NULL AS `NULL`,`selected`.`total_grade` AS `total_grade`,`selected`.`attempted_grade` AS `attempted_grade` from `selected` where (`selected`.`username_matches` = 1) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;

--
-- Final view structure for view `student_scores`
--

/*!50001 DROP VIEW IF EXISTS `student_scores`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = latin1 */;
/*!50001 SET character_set_results     = latin1 */;
/*!50001 SET collation_connection      = latin1_swedish_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `student_scores` AS select `e`.`studentID` AS `studentID`,`e`.`courseNumber` AS `courseNumber`,`e`.`sectionNumber` AS `sectionNumber`,`e`.`term` AS `term`,coalesce(((100 * sum((case when (`c`.`possible` > 0) then (`c`.`weight` * (cast(`c`.`earned` as decimal(60,30)) / `c`.`possible`)) else 0 end))) / nullif(sum((case when (`c`.`possible` > 0) then `c`.`weight` else 0 end)),0)),0) AS `total_grade`,((100 * sum((case when (`c`.`attempted` > 0) then (`c`.`weight` * (cast(`c`.`earned` as decimal(60,30)) / `c`.`attempted`)) else 0 end))) / nullif(sum((case when (`c`.`attempted` > 0) then `c`.`weight` else 0 end)),0)) AS `attempted_grade` from (`Enrolled` `e` left join `category_scores` `c` on(((`c`.`studentID` = `e`.`studentID`) and (`c`.`courseNumber` = `e`.`courseNumber`) and (`c`.`sectionNumber` = `e`.`sectionNumber`) and (`c`.`term` = `e`.`term`)))) group by `e`.`studentID`,`e`.`courseNumber`,`e`.`sectionNumber`,`e`.`term` */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-09 22:58:15
