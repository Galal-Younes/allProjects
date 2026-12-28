import java.sql.*;

public class DBConnection {

    private static final String URL =
            "jdbc:sqlserver://localhost:1433;"
          + "databaseName=RestaurantDB;"
          + "encrypt=true;trustServerCertificate=true";

    private static final String USER = "restaurant_app";

    private static final String PASSWORD = readPassword();

    private static String readPassword() {
        String fromEnv = System.getenv("RESTAURANT_DB_PASSWORD");
        return (fromEnv == null) ? "" : fromEnv;
    }

    public static Connection getConnection() throws SQLException {

        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
