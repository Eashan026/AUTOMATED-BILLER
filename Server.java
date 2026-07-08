import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * QuickBill Server
 * ----------------
 * Entry point. Registers every route ("context") and starts the server.
 * Uses only the JDK's built-in com.sun.net.httpserver -- no Spring, no
 * Maven, nothing to install beyond a JDK.
 *
 * Run with:
 *   javac *.java
 *   java Server
 */
public class Server {
    public static void main(String[] args) throws Exception {
        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/api/products", new ProductHandler());   // + /api/products/{id}
        server.createContext("/api/bills", new BillHandler());         // + /api/bills/{id}
        server.createContext("/api/dashboard", new DashboardHandler());

        server.createContext("/", new StaticFileHandler());            // static frontend files

        server.setExecutor(Executors.newFixedThreadPool(16));
        server.start();

        System.out.println("QuickBill server running at http://localhost:" + port);
    }
}
