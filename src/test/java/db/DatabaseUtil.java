package db;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.*;

/**
 * Database Utility for Karate Test Framework.
 * Provides JDBC-based database validation with retry mechanism.
 *
 * Usage in Karate:
 * Java.type('db.DatabaseUtil').query(dbUrl, dbUser, dbPassword, sql)
 * Java.type('db.DatabaseUtil').queryWithRetry(dbUrl, dbUser, dbPassword, sql, maxAttempts, intervalMs)
 */
public class DatabaseUtil {

    private static final Logger logger = LoggerFactory.getLogger(DatabaseUtil.class);

    /**
     * Executes a SQL query and returns the results as a List of Maps.
     * Each row becomes a Map with column names as keys.
     *
     * @param dbUrl      JDBC connection URL
     * @param dbUser     Database username
     * @param dbPassword Database password
     * @param sql        SQL query to execute
     * @return List of maps representing rows, or empty list if no results
     */
    public static List<Map<String, Object>> query(String dbUrl,
                                                   String dbUser,
                                                   String dbPassword,
                                                   String sql) {
        return query(dbUrl, dbUser, dbPassword, sql, null);
    }

    /**
     * Executes a SQL query with parameters and returns the results.
     *
     * @param dbUrl      JDBC connection URL
     * @param dbUser     Database username
     * @param dbPassword Database password
     * @param sql        SQL query with placeholders (?)
     * @param params     Parameter values for prepared statement
     * @return List of maps representing rows
     */
    public static List<Map<String, Object>> query(String dbUrl,
                                                   String dbUser,
                                                   String dbPassword,
                                                   String sql,
                                                   Object[] params) {
        logger.info("Executing DB query: {}", sql);

        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;

        try {
            conn = getConnection(dbUrl, dbUser, dbPassword);
            stmt = conn.prepareStatement(sql);

            // Set parameters if provided
            if (params != null && params.length > 0) {
                for (int i = 0; i < params.length; i++) {
                    stmt.setObject(i + 1, params[i]);
                }
            }

            rs = stmt.executeQuery();
            List<Map<String, Object>> results = resultSetToList(rs);

            logger.info("Query returned {} rows", results.size());
            return results;

        } catch (SQLException e) {
            logger.error("Database query failed: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to execute database query: " + e.getMessage(), e);
        } finally {
            closeResources(conn, stmt, rs);
        }
    }

    /**
     * Executes a query with retry mechanism.
     * Useful for waiting for async operations to complete and data to be persisted.
     *
     * @param dbUrl        JDBC connection URL
     * @param dbUser       Database username
     * @param dbPassword   Database password
     * @param sql          SQL query to execute
     * @param maxAttempts  Maximum number of retry attempts
     * @param intervalMs   Time to wait between retries in milliseconds
     * @return List of maps representing rows
     */
    public static List<Map<String, Object>> queryWithRetry(String dbUrl,
                                                             String dbUser,
                                                             String dbPassword,
                                                             String sql,
                                                             int maxAttempts,
                                                             long intervalMs) {
        return queryWithRetry(dbUrl, dbUser, dbPassword, sql, null, maxAttempts, intervalMs);
    }

    /**
     * Executes a query with retry mechanism and parameters.
     *
     * @param dbUrl        JDBC connection URL
     * @param dbUser       Database username
     * @param dbPassword   Database password
     * @param sql          SQL query with placeholders
     * @param params       Parameter values
     * @param maxAttempts  Maximum number of retry attempts
     * @param intervalMs   Time to wait between retries in milliseconds
     * @return List of maps representing rows
     */
    public static List<Map<String, Object>> queryWithRetry(String dbUrl,
                                                             String dbUser,
                                                             String dbPassword,
                                                             String sql,
                                                             Object[] params,
                                                             int maxAttempts,
                                                             long intervalMs) {
        logger.info("Executing DB query with retry - maxAttempts: {}, intervalMs: {}",
                    maxAttempts, intervalMs);

        int attempt = 0;
        Exception lastException = null;
        long currentInterval = intervalMs;

        while (attempt < maxAttempts) {
            attempt++;
            try {
                List<Map<String, Object>> results = query(dbUrl, dbUser, dbPassword, sql, params);

                // If we need at least one result, retry until we get it
                if (!results.isEmpty()) {
                    logger.info("Query succeeded on attempt {}/{} with {} rows",
                               attempt, maxAttempts, results.size());
                    return results;
                }

                logger.info("Attempt {}/{} returned no results, retrying...",
                           attempt, maxAttempts);

            } catch (Exception e) {
                lastException = e;
                logger.warn("Attempt {}/{} failed: {}", attempt, maxAttempts, e.getMessage());
            }

            // Wait before retrying with exponential backoff (except on last attempt)
            if (attempt < maxAttempts) {
                try {
                    logger.debug("Waiting {}ms before retry attempt {}", currentInterval, attempt + 1);
                    Thread.sleep(currentInterval);
                    currentInterval = Math.min(currentInterval * 2, 30000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Retry interrupted", ie);
                }
            }
        }

        // All attempts exhausted
        String errorMsg = String.format("Query failed after %d attempts", maxAttempts);
        if (lastException != null) {
            throw new RuntimeException(errorMsg, lastException);
        }
        logger.warn("{} - returning empty results", errorMsg);
        return Collections.emptyList();
    }

    /**
     * Executes a query and expects exactly one row.
     * Throws exception if no rows or more than one row is returned.
     *
     * @param dbUrl      JDBC connection URL
     * @param dbUser     Database username
     * @param dbPassword Database password
     * @param sql        SQL query to execute
     * @return Single map representing the row
     */
    public static Map<String, Object> querySingle(String dbUrl,
                                                    String dbUser,
                                                    String dbPassword,
                                                    String sql) {
        return querySingle(dbUrl, dbUser, dbPassword, sql, null);
    }

    /**
     * Executes a query with parameters and expects exactly one row.
     *
     * @param dbUrl      JDBC connection URL
     * @param dbUser     Database username
     * @param dbPassword Database password
     * @param sql        SQL query with placeholders
     * @param params     Parameter values
     * @return Single map representing the row
     */
    public static Map<String, Object> querySingle(String dbUrl,
                                                    String dbUser,
                                                    String dbPassword,
                                                    String sql,
                                                    Object[] params) {
        List<Map<String, Object>> results = query(dbUrl, dbUser, dbPassword, sql, params);

        if (results.isEmpty()) {
            throw new RuntimeException("Expected one row, but got none. SQL: " + sql);
        }

        if (results.size() > 1) {
            throw new RuntimeException("Expected one row, but got " + results.size() +
                                       ". SQL: " + sql);
        }

        return results.get(0);
    }

    /**
     * Executes an update/insert/delete statement.
     *
     * @param dbUrl      JDBC connection URL
     * @param dbUser     Database username
     * @param dbPassword Database password
     * @param sql        SQL statement to execute
     * @return Number of rows affected
     */
    public static int execute(String dbUrl,
                               String dbUser,
                               String dbPassword,
                               String sql) {
        return execute(dbUrl, dbUser, dbPassword, sql, null);
    }

    /**
     * Executes an update/insert/delete statement with parameters.
     *
     * @param dbUrl      JDBC connection URL
     * @param dbUser     Database username
     * @param dbPassword Database password
     * @param sql        SQL statement with placeholders
     * @param params     Parameter values
     * @return Number of rows affected
     */
    public static int execute(String dbUrl,
                               String dbUser,
                               String dbPassword,
                               String sql,
                               Object[] params) {
        logger.info("Executing DB update: {}", sql);

        Connection conn = null;
        PreparedStatement stmt = null;

        try {
            conn = getConnection(dbUrl, dbUser, dbPassword);
            stmt = conn.prepareStatement(sql);

            // Set parameters if provided
            if (params != null && params.length > 0) {
                for (int i = 0; i < params.length; i++) {
                    stmt.setObject(i + 1, params[i]);
                }
            }

            int rowsAffected = stmt.executeUpdate();
            logger.info("Statement affected {} rows", rowsAffected);
            return rowsAffected;

        } catch (SQLException e) {
            logger.error("Database execute failed: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to execute database statement: " + e.getMessage(), e);
        } finally {
            closeResources(conn, stmt, null);
        }
    }

    /**
     * Checks if a record exists in the database.
     *
     * @param dbUrl      JDBC connection URL
     * @param dbUser     Database username
     * @param dbPassword Database password
     * @param sql        SQL query that returns at least one row if record exists
     * @return true if record exists, false otherwise
     */
    public static boolean exists(String dbUrl,
                                  String dbUser,
                                  String dbPassword,
                                  String sql) {
        List<Map<String, Object>> results = query(dbUrl, dbUser, dbPassword, sql);
        return !results.isEmpty();
    }

    /**
     * Gets a count of records matching the query.
     *
     * @param dbUrl      JDBC connection URL
     * @param dbUser     Database username
     * @param dbPassword Database password
     * @param table      Table name (validated against SQL injection)
     * @param whereClause Optional WHERE clause (without the WHERE keyword) — use parameterized queries for user input
     * @return Count of records
     */
    public static int count(String dbUrl,
                             String dbUser,
                             String dbPassword,
                             String table,
                             String whereClause) {
        // Validate table name to prevent SQL injection
        if (!table.matches("^[a-zA-Z_][a-zA-Z0-9_.]*$")) {
            throw new IllegalArgumentException("Invalid table name: " + table);
        }

        String sql = "SELECT COUNT(*) as cnt FROM " + table;
        if (whereClause != null && !whereClause.trim().isEmpty()) {
            sql += " WHERE " + whereClause;
        }

        Map<String, Object> result = querySingle(dbUrl, dbUser, dbPassword, sql);
        return ((Number) result.get("cnt")).intValue();
    }

    // Private helper methods

    private static Connection getConnection(String dbUrl, String dbUser, String dbPassword)
            throws SQLException {
        try {
            return DriverManager.getConnection(dbUrl, dbUser, dbPassword);
        } catch (SQLException e) {
            logger.error("Failed to get database connection: {}", e.getMessage());
            throw e;
        }
    }

    private static List<Map<String, Object>> resultSetToList(ResultSet rs) throws SQLException {
        List<Map<String, Object>> results = new ArrayList<>();
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();

        while (rs.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= columnCount; i++) {
                String columnName = metaData.getColumnLabel(i);
                Object value = rs.getObject(i);
                row.put(columnName, value);
            }
            results.add(row);
        }

        return results;
    }

    private static void closeResources(Connection conn, Statement stmt, ResultSet rs) {
        if (rs != null) {
            try {
                rs.close();
            } catch (SQLException e) {
                logger.warn("Failed to close ResultSet: {}", e.getMessage());
            }
        }
        if (stmt != null) {
            try {
                stmt.close();
            } catch (SQLException e) {
                logger.warn("Failed to close Statement: {}", e.getMessage());
            }
        }
        if (conn != null) {
            try {
                conn.close();
            } catch (SQLException e) {
                logger.warn("Failed to close Connection: {}", e.getMessage());
            }
        }
    }
}
