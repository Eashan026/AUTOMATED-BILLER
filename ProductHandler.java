import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 *   GET    /api/products            -> list all (optionally ?search=x)
 *   GET    /api/products/{id}       -> single product
 *   POST   /api/products            -> add new product {name, price, stock, category}
 *   PUT    /api/products/{id}       -> update a product
 *   DELETE /api/products/{id}       -> remove a product
 *
 * No login is required here -- QuickBill is designed as a single-counter
 * internal tool (like real POS software running at a shop counter), not
 * a multi-user public site. Auth could be bolted on the same way the
 * marketplace project did it, if needed.
 */
public class ProductHandler implements HttpHandler {
    static final String BASE = "/api/products";

    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        if (path.equals(BASE) || path.equals(BASE + "/")) {
            if (method.equalsIgnoreCase("GET")) {
                Map<String, String> params = Util.queryParams(exchange);
                List<Product> results = Store.searchProducts(params.get("search"));
                Util.sendJson(exchange, 200, Store.toJsonArray(results));
            } else if (method.equalsIgnoreCase("POST")) {
                createProduct(exchange);
            } else {
                Util.sendError(exchange, 405, "Method Not Allowed");
            }
            return;
        }

        String id = path.substring((BASE + "/").length());

        if (method.equalsIgnoreCase("GET")) {
            Product p = Store.getProduct(id);
            if (p == null) { Util.sendError(exchange, 404, "Product not found"); return; }
            Util.sendJson(exchange, 200, p.toJson());

        } else if (method.equalsIgnoreCase("PUT")) {
            Map<String, String> body = Json.parseFlatObject(Util.readBody(exchange));
            Product updated = Store.updateProduct(id, body);
            if (updated == null) { Util.sendError(exchange, 404, "Product not found"); return; }
            Util.sendJson(exchange, 200, updated.toJson());

        } else if (method.equalsIgnoreCase("DELETE")) {
            boolean ok = Store.deleteProduct(id);
            if (!ok) { Util.sendError(exchange, 404, "Product not found"); return; }
            Util.sendJson(exchange, 200, "{\"status\":\"deleted\"}");

        } else {
            Util.sendError(exchange, 405, "Method Not Allowed");
        }
    }

    private void createProduct(HttpExchange exchange) throws IOException {
        Map<String, String> body = Json.parseFlatObject(Util.readBody(exchange));
        try {
            String name = body.get("name");
            double price = Double.parseDouble(body.get("price"));
            int stock = Integer.parseInt(body.getOrDefault("stock", "0"));
            String category = body.getOrDefault("category", "General");

            if (name == null || name.isEmpty() || price < 0 || stock < 0) {
                Util.sendError(exchange, 400, "Invalid product data");
                return;
            }

            Product p = Store.createProduct(name, price, stock, category);
            Util.sendJson(exchange, 200, p.toJson());
        } catch (Exception e) {
            Util.sendError(exchange, 400, "Invalid product data");
        }
    }
}
