import java.sql.*;
import java.util.Scanner;

public class ShoppingCartCLI {
   // STEP 1: Set JDBC driver name and database URL exactly as your TA showed
   static final String JDBC_DRIVER = "com.mysql.jdbc.Driver";  
   
   // Make sure you replace 'YOUR_DB_NAME' with your actual database name
   static final String DB_URL = "jdbc:mysql://localhost/shop_db?useSSL=false"; 

   // Database credentials
   static final String USER = "root";
   static final String PASS = "Abhi@2007"; // Update with your password

   public static void main(String[] args) {
       Connection conn = null;
       Scanner scanner = new Scanner(System.in);
       
       try {
           // STEP 2: Register JDBC driver
           Class.forName(JDBC_DRIVER);

           // STEP 3: Open a connection
           System.out.println("Connecting to database...");
           conn = DriverManager.getConnection(DB_URL, USER, PASS);
           
           // Assuming a hardcoded user ID for this project demonstration
           int currentUserId = 1;
           boolean running = true;

           while(running) {
               System.out.println("\n--- Shopping Cart Menu ---");
	       System.out.println("1. View Available Products");
               System.out.println("2. Add Product to Cart");
               System.out.println("3. Checkout");
               System.out.println("4. Exit");
               System.out.print("Enter choice: ");
               int choice = scanner.nextInt();

               switch(choice) {
		   case 1:
			   displayProducts(conn);
			   break;
                   case 2:
                       System.out.print("Enter Product ID: ");
                       int prodId = scanner.nextInt();
                       System.out.print("Enter Quantity: ");
                       int qty = scanner.nextInt();
                       addToCart(conn, currentUserId, prodId, qty);
                       break;
                   case 3:
                       checkout(conn, currentUserId);
                       break;
                   case 4:
                       running = false;
                       break;
                   default:
                       System.out.println("Invalid choice.");
               }
           }
       } catch(SQLException se) {
           se.printStackTrace();
       } catch(Exception e) {
           e.printStackTrace();
       } finally {
           // finally block used to close resources, strictly following your TA's format
           try {
               if(conn != null) conn.close();
           } catch(SQLException se) {
               se.printStackTrace();
           }
           scanner.close();
       }
       System.out.println("Goodbye!");
   }

   // USE CASE 3: Display available products (NOW WITH NAMES)
   public static void displayProducts(Connection conn) {
       Statement stmt = null;
       ResultSet rs = null;

       try {
           System.out.println("\n--- Available Products ---");
           // 1. Updated the headers to include Name and made it 25 characters wide
           System.out.printf("%-5s | %-25s | %-10s | %-10s\n", "ID", "Name", "Price", "Stock");
           System.out.println("-------------------------------------------------------------");

           stmt = conn.createStatement();
           // 2. Added 'name' right after product_id in the SELECT query
           String sql = "SELECT product_id, name, price, stock_quantity FROM Products WHERE stock_quantity > 0";
           rs = stmt.executeQuery(sql);

           while (rs.next()) {
               int id = rs.getInt("product_id");
               String name = rs.getString("name"); // 3. Fetched the name from the ResultSet
               double price = rs.getDouble("price");
               int stock = rs.getInt("stock_quantity");
               
               // 4. Updated the print statement to output the name in the middle
               System.out.printf("%-5d | %-25s | %-10.2f | %-10d\n", id, name, price, stock);
           }
           System.out.println("-------------------------------------------------------------\n");

       } catch(SQLException se) {
           se.printStackTrace();
       } finally {
           // Close resources
           try { if (rs != null) rs.close(); } catch (SQLException e) {}
           try { if (stmt != null) stmt.close(); } catch (SQLException e) {}
       }
   }

   public static void addToCart(Connection conn, int userId, int productId, int quantity) {
       PreparedStatement checkStmt = null;
       PreparedStatement cartStmt = null;
       PreparedStatement invStmt = null;

       try {
           conn.setAutoCommit(false); // Start transaction

           // Validation: Check inventory
           String checkSql = "SELECT stock_quantity FROM Products WHERE product_id = ?";
           checkStmt = conn.prepareStatement(checkSql);
           checkStmt.setInt(1, productId);
           ResultSet rs = checkStmt.executeQuery();
           
           if (rs.next()) {
               int stock = rs.getInt("stock_quantity");
               if (stock < quantity) {
                   System.out.println("Validation Failed: Not enough stock.");
                   return; 
               }
           } else {
               System.out.println("Validation Failed: Product not found.");
               return;
           }

           // Update cart
           String cartSql = "INSERT INTO Cart_Items (user_id, product_id, quantity) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE quantity = quantity + ?";
           cartStmt = conn.prepareStatement(cartSql);
           cartStmt.setInt(1, userId);
           cartStmt.setInt(2, productId);
           cartStmt.setInt(3, quantity);
           cartStmt.setInt(4, quantity);
           cartStmt.executeUpdate();

           conn.commit();
           System.out.println("Added to cart and inventory updated successfully.");

       } catch(SQLException se) {
           se.printStackTrace();
           System.out.println("Rolling back Add to Cart transaction...");
           try {
               if (conn != null) conn.rollback();
           } catch (SQLException se2) {
               se2.printStackTrace();
           }
       } finally {
           // Close statements manually
           try { if (checkStmt != null) checkStmt.close(); } catch (SQLException e) {}
           try { if (cartStmt != null) cartStmt.close(); } catch (SQLException e) {}
           try { if (invStmt != null) invStmt.close(); } catch (SQLException e) {}
           try { conn.setAutoCommit(true); } catch (SQLException e) {} // Reset auto-commit state
       }
   }

   // USE CASE 2: Checkout (reduce wallet, generate bill, clear cart)
   public static void checkout(Connection conn, int userId) {
       PreparedStatement totalStmt = null;
       PreparedStatement walletStmt = null;
       PreparedStatement deductStmt = null;
       PreparedStatement billStmt = null;
       PreparedStatement billItemsStmt = null;
       PreparedStatement clearCartStmt = null;
       PreparedStatement invStmt = null;
       try {
           conn.setAutoCommit(false); // Start transaction

           // 1. Get Cart Total
           String totalSql = "SELECT SUM(c.quantity * p.price) as total FROM Cart_Items c JOIN Products p ON c.product_id = p.product_id WHERE c.user_id = ?";
           totalStmt = conn.prepareStatement(totalSql);
           totalStmt.setInt(1, userId);
           ResultSet rsTotal = totalStmt.executeQuery();
           
           double totalAmount = 0;
           if (rsTotal.next() && rsTotal.getObject("total") != null) {
               totalAmount = rsTotal.getDouble("total");
           } else {
               System.out.println("Validation Failed: Cart is empty.");
               return;
           }

           // 2. Validate Wallet Balance
           String walletSql = "SELECT wallet_balance FROM Users WHERE user_id = ?";
           walletStmt = conn.prepareStatement(walletSql);
           walletStmt.setInt(1, userId);
           ResultSet rsWallet = walletStmt.executeQuery();
           
           if (rsWallet.next()) {
               double balance = rsWallet.getDouble("wallet_balance");
               if (balance < totalAmount) {
                   System.out.println("Validation Failed: Insufficient wallet balance.");
                   return;
               }
           }

           // 3. Reduce Wallet Balance
           String deductSql = "UPDATE Users SET wallet_balance = wallet_balance - ? WHERE user_id = ?";
           deductStmt = conn.prepareStatement(deductSql);
           deductStmt.setDouble(1, totalAmount);
           deductStmt.setInt(2, userId);
           deductStmt.executeUpdate();
	   
	   String invSql = "UPDATE Products p JOIN Cart_Items c ON p.product_id = c.product_id SET p.stock_quantity = p.stock_quantity - c.quantity WHERE c.user_id = ?";
           invStmt = conn.prepareStatement(invSql);
           invStmt.setInt(1, userId);
           invStmt.executeUpdate();

           // 4. Generate Bill
           String billSql = "INSERT INTO Bills (user_id, total_amount, bill_date) VALUES (?, ?, CURRENT_TIMESTAMP)";
           billStmt = conn.prepareStatement(billSql, Statement.RETURN_GENERATED_KEYS);
           billStmt.setInt(1, userId);
           billStmt.setDouble(2, totalAmount);
           billStmt.executeUpdate();
           
           int billId = -1;
           ResultSet keys = billStmt.getGeneratedKeys();
           if (keys.next()) {
               billId = keys.getInt(1);
           }

           // 5. Generate Bill Items (Composition)
           String billItemsSql = "INSERT INTO Bill_Items (bill_id, product_id, quantity, price) SELECT ?, c.product_id, c.quantity, p.price FROM Cart_Items c JOIN Products p ON c.product_id = p.product_id WHERE c.user_id = ?";
           billItemsStmt = conn.prepareStatement(billItemsSql);
           billItemsStmt.setInt(1, billId);
           billItemsStmt.setInt(2, userId);
           billItemsStmt.executeUpdate();

           // 6. Clear Cart
           String clearSql = "DELETE FROM Cart_Items WHERE user_id = ?";
           clearCartStmt = conn.prepareStatement(clearSql);
           clearCartStmt.setInt(1, userId);
           clearCartStmt.executeUpdate();

           conn.commit();
           System.out.println("Checkout successful! Bill ID: " + billId + " generated.");

       } catch(SQLException se) {
           se.printStackTrace();
           System.out.println("Rolling back Checkout transaction...");
           try {
               if (conn != null) conn.rollback();
           } catch (SQLException se2) {
               se2.printStackTrace();
           }
       } finally {
           // Close statements manually
           try { if (totalStmt != null) totalStmt.close(); } catch (SQLException e) {}
           try { if (walletStmt != null) walletStmt.close(); } catch (SQLException e) {}
           try { if (deductStmt != null) deductStmt.close(); } catch (SQLException e) {}
           try { if (billStmt != null) billStmt.close(); } catch (SQLException e) {}
           try { if (billItemsStmt != null) billItemsStmt.close(); } catch (SQLException e) {}
           try { if (clearCartStmt != null) clearCartStmt.close(); } catch (SQLException e) {}
           try { conn.setAutoCommit(true); } catch (SQLException e) {} // Reset auto-commit state
       }
   }
}
