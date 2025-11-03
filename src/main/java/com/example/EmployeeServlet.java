package com.example;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

// Use 'javax' for Tomcat 9
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * This servlet connects to an H2 database to display employee records.
 */
// This servlet will be at the URL '/employee'
@WebServlet("/employee")
public class EmployeeServlet extends HttpServlet {

    // JDBC Connection Details for H2 Database
    // This will create a database file "employeedb" in your user home directory
    private static final String DB_URL = "jdbc:h2:~/employeedb";
    private static final String DB_USER = "sa"; // sa = system admin
    private static final String DB_PASSWORD = "";

    /**
     * The init() method is called by Tomcat ONCE when the servlet is first loaded.
     * We will use it to create our database table and add some sample data.
     */
    @Override
    public void init() throws ServletException {
        try {
            // Load the H2 JDBC Driver
            Class.forName("org.h2.Driver");

            // Open a connection
            Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
            Statement stmt = conn.createStatement();

            // 1. Create the 'Employee' table if it doesn't already exist
            String createTableSQL = "CREATE TABLE IF NOT EXISTS Employee (" +
                                    "  EmpID INT PRIMARY KEY, " +
                                    "  Name VARCHAR(255), " +
                                    "  Salary DECIMAL(10, 2)" +
                                    ")";
            stmt.execute(createTableSQL);

            // 2. Add sample data (only if table is empty)
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM Employee");
            if (rs.next() && rs.getInt(1) == 0) {
                stmt.execute("INSERT INTO Employee VALUES (101, 'Alice Smith', 75000)");
                stmt.execute("INSERT INTO Employee VALUES (102, 'Bob Johnson', 85000)");
                stmt.execute("INSERT INTO Employee VALUES (103, 'Charlie Brown', 60000)");
            }

            System.out.println("Database initialized successfully!");
            stmt.close();
            conn.close();

        } catch (ClassNotFoundException | SQLException e) {
            // This is a serious error, throw it to stop the servlet
            throw new ServletException("Could not initialize database", e);
        }
    }

    /**
     * The doGet() method handles all GET requests (from our form and link).
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        // Get the 'empId' parameter from the URL.
        // It will be 'null' if the user clicked "View All".
        String empId = request.getParameter("empId");

        response.setContentType("text/html");
        PrintWriter out = response.getWriter();

        Connection conn = null;
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            // 1. Get a connection to the database
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
            String sql;

            // 2. --- THIS IS THE MAIN LOGIC ---
            // Check if the user is searching for an ID
            if (empId != null && !empId.trim().isEmpty()) {
                // User is searching
                sql = "SELECT * FROM Employee WHERE EmpID = ?";
                pstmt = conn.prepareStatement(sql);
                // Set the ID as a parameter (prevents SQL injection)
                pstmt.setInt(1, Integer.parseInt(empId));
            } else {
                // User wants to see all employees
                sql = "SELECT * FROM Employee";
                pstmt = conn.prepareStatement(sql);
            }

            // 3. Execute the query
            rs = pstmt.executeQuery();

            // 4. --- DYNAMICALLY RENDER THE HTML RESPONSE ---
            out.println("<html><head><title>Employee Records</title></head><body>");
            out.println("<h2>Employee Records</h2>");

            // --- Render the search form again at the top of the results ---
            out.println("<form action='employee' method='GET'>");
            out.println("Enter Employee ID: <input type='text' name='empId' />");
            out.println("<input type='submit' value='Search' />");
            out.println("</form><br/>");
            out.println("<a href='employee'>Clear Search (View All)</a>");
            out.println("<hr/>");

            // 5. Render the results in a table
            out.println("<table border='1' cellpadding='5'>");
            out.println("<tr><th>ID</th><th>Name</th><th>Salary</th></tr>");

            boolean hasResults = false;
            while (rs.next()) {
                hasResults = true;
                out.println("<tr>");
                out.println("<td>" + rs.getInt("EmpID") + "</td>");
                out.println("<td>" + rs.getString("Name") + "</td>");
                out.println("<td>" + rs.getBigDecimal("Salary") + "</td>");
                out.println("</tr>");
            }
            
            out.println("</table>");

            if (!hasResults) {
                out.println("<p>No employee found.</p>");
            }

            out.println("</body></html>");

        } catch (SQLException e) {
            // Handle any database errors
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.println("<html><body><h2>Error</h2><p>Database error: " + e.getMessage() + "</p></body></html>");
            e.printStackTrace();
        } catch (NumberFormatException e) {
            // Handle if user types "abc" as an ID
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.println("<html><body><h2>Error</h2><p>Invalid Employee ID format. Please enter a number.</p></body></html>");
        } finally {
            // 6. IMPORTANT: Always close resources
            try {
                if (rs != null) rs.close();
                if (pstmt != null) pstmt.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
            out.close();
        }
    }
}