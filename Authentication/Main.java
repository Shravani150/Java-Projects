package Authentication;

// With Exception Handling 

// sql imports
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.Scanner;

/* ---------- Custom Exceptions ---------- */

class WeakPasswordException extends Exception {
    public WeakPasswordException(String message) {
        super(message);
    }
}

class AccountLockedException extends Exception {
    public AccountLockedException(String message) {
        super(message);
    }
}

/* ---------- User Class ---------- */

class User {

    private String username;
    private String password;
    private int failedAttempts;
    private boolean isLocked;

    // Constructor with exception
    public User(String username, String password) throws WeakPasswordException {

        if (!isStrongPassword(password)) {
            throw new WeakPasswordException(
                    "Password must be at least 8 characters and include uppercase, lowercase, digit, and special character.");
        }

        this.username = username;
        this.password = password;
        this.failedAttempts = 0;
        this.isLocked = false;
    }

    // Step 2 in MySql Integration (Insertion of user data into the schema)
    public void saveToDatabase() throws SQLException {
        String sql = "INSERT INTO users (username, password, failed_attempts, is_locked) VALUES (?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, this.username);
            stmt.setString(2, this.password);
            stmt.setInt(3, this.failedAttempts);
            stmt.setBoolean(4, this.isLocked);
            stmt.executeUpdate();
            System.out.println("User saved to database!");
        }
    }

    // Step 3(part A) of mysql integration (save and update the no. of failed
    // attempts + if locked)
    public void updateLoginStatus() throws SQLException {
        String sql = "UPDATE users SET failed_attempts = ?, is_locked = ? WHERE username = ?";
        try (Connection conn = DBConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, this.failedAttempts);
            stmt.setBoolean(2, this.isLocked);
            stmt.setString(3, this.username);
            stmt.executeUpdate();
        }
    }

    // Step 3(part B) of mysql integration (when app restarts check if user already
    // exists)
    public static User loadFromDatabase(String username) throws SQLException, WeakPasswordException {
        String sql = "SELECT * FROM users WHERE username = ?";
        try (Connection conn = DBConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, username);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                User user = new User(rs.getString("username"), rs.getString("password"));
                user.failedAttempts = rs.getInt("failed_attempts");
                user.isLocked = rs.getBoolean("is_locked");
                return user;
            }
            return null;
        }
    }

    // Static password strength checker
    public static boolean isStrongPassword(String password) {

        if (password.length() < 8) {
            return false;
        }

        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        boolean hasSpecial = false;

        for (int i = 0; i < password.length(); i++) {
            char ch = password.charAt(i);

            if (Character.isUpperCase(ch))
                hasUpper = true;
            else if (Character.isLowerCase(ch))
                hasLower = true;
            else if (Character.isDigit(ch))
                hasDigit = true;
            else
                hasSpecial = true;
        }

        return hasUpper && hasLower && hasDigit && hasSpecial;
    }

    // Login method with exception
    public void login(String enteredPassword) throws AccountLockedException {

        if (isLocked) {
            throw new AccountLockedException(
                    "Account is already locked due to multiple failed login attempts.");
        }

        if (password.equals(enteredPassword)) {
            System.out.println("Login successful!");
            failedAttempts = 0;
        } else {
            failedAttempts++;
            System.out.println("Wrong password.");

            if (failedAttempts >= 3) {
                isLocked = true;
                throw new AccountLockedException(
                        "Account locked after 3 failed login attempts.");
            }
        }
    }
}

/* ---------- Main Class ---------- */

public class Main {

    public static void main(String[] args) {

        Scanner sc = new Scanner(System.in);
        System.out.print("Enter username: ");
        String username = sc.nextLine();

        User user = null;

        // Check if user already exists in MySQL
        try {
            user = User.loadFromDatabase(username);
        } catch (SQLException | WeakPasswordException e) {
            System.out.println("Database error: " + e.getMessage());
        }

        if (user == null) {
            // --- NEW USER → REGISTER ---
            while (true) {
                System.out.print("Set password: ");
                String password = sc.nextLine();
                try {
                    user = new User(username, password);
                    user.saveToDatabase();
                    System.out.println("User registered successfully!\n");
                    break;
                } catch (WeakPasswordException e) {
                    System.out.println(e.getMessage());
                    System.out.println("Please try again.\n");
                } catch (SQLException e) {
                    System.out.println("Failed to save user: " + e.getMessage());
                    break;
                }
            }
        } else {
            // --- RETURNING USER → SKIP REGISTRATION ---
            System.out.println("Welcome back, " + username + "!\n");
        }

        // --- LOGIN ---
        int attempts = 0;
        while (attempts < 3) {
            System.out.print("Enter password to login: ");
            String enteredPassword = sc.nextLine().trim();
            if (enteredPassword.isEmpty()) {
                continue;
            }
            attempts++;
            try {
                user.login(enteredPassword);
                user.updateLoginStatus();
                break;
            } catch (AccountLockedException e) {
                System.out.println(e.getMessage());
                try {
                    user.updateLoginStatus();
                } catch (Exception ex) {
                }
                break;
            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
            }
            try {
                user.updateLoginStatus();
            } catch (Exception ex) {
            }
        }
        sc.close();
    }
}