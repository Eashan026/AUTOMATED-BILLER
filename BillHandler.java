import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 *   POST /api/bills          -> generate a new bill (the "automated" part:
 *                                given a cart + discount/tax %, the server
 *                                computes everything and assigns the next
 *                                invoice number automatically)
 *   GET  /api/bills          -> bill history, optionally ?search=x
 *                                (matches invoice number or customer name)
 *   GET  /api/bills/{id}     -> a single bill, for the printable invoice view
 */
public class BillHandler implements HttpHandler {
    static final String BASE = "/api/bills";

    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        if (path.equals(BASE) || path.equals(BASE + "/")) {
            if (method.equalsIgnoreCase("GET")) {
                Map<String, String> params = Util.queryParams(exchange);
                List<Bill> results = Store.searchBills(params.get("search"));
                Util.sendJson(exchange, 200, Store.billsToJsonArray(results));
            } else if (method.equalsIgnoreCase("POST")) {
                generateBill(exchange);
            } else {
                Util.sendError(exchange, 405, "Method Not Allowed");
            }
            return;
        }

        String id = path.substring((BASE + "/").length());
        if (method.equalsIgnoreCase("GET")) {
            Bill bill = Store.getBill(id);
            if (bill == null) { Util.sendError(exchange, 404, "Bill not found"); return; }
            Util.sendJson(exchange, 200, bill.toJson());
        } else {
            Util.sendError(exchange, 405, "Method Not Allowed");
        }
    }

    private void generateBill(HttpExchange exchange) throws IOException {
        Map<String, String> body = Json.parseFlatObject(Util.readBody(exchange));

        String customerName = body.get("customerName");
        String customerPhone = body.get("customerPhone");
        double discountPercent = parseDoubleOr(body.get("discountPercent"), 0);
        double taxPercent = parseDoubleOr(body.get("taxPercent"), 0);
        List<Map<String, String>> items = Json.parseArrayOfObjects(body.get("items"));

        try {
            Bill bill = Store.createBill(customerName, customerPhone, items, discountPercent, taxPercent);
            Util.sendJson(exchange, 200, bill.toJson());
        } catch (IllegalArgumentException e) {
            Util.sendError(exchange, 400, e.getMessage());
        }
    }

    private double parseDoubleOr(String s, double fallback) {
        try { return Double.parseDouble(s); } catch (Exception e) { return fallback; }
    }
}
