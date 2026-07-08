import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;

/**
 * GET /api/dashboard -> { totalRevenue, totalBills, totalProducts,
 *                          lowStockCount, lowStockItems: [...] }
 */
public class DashboardHandler implements HttpHandler {
    public void handle(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            Util.sendError(exchange, 405, "Method Not Allowed");
            return;
        }
        Util.sendJson(exchange, 200, Store.dashboardJson());
    }
}
