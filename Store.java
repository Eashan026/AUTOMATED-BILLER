import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Store
 * -----
 * The entire "database" for QuickBill, kept in memory. Two collections:
 * products (the inventory) and bills (generated invoices). No external
 * database is used -- everything lives here for as long as the server
 * process runs.
 */
public class Store {

    static final int LOW_STOCK_THRESHOLD = 5;

    static final Map<String, Product> products = new ConcurrentHashMap<>(); // productId -> Product
    static final Map<String, Bill> bills = new ConcurrentHashMap<>();       // billId -> Bill

    static final AtomicInteger productSeq = new AtomicInteger(0);
    static final AtomicInteger billSeq = new AtomicInteger(0);

    // ---------- Seed demo inventory so the system isn't empty on first run ----------
    static {
        createProduct("Notebook A5", 60.0, 100, "Stationery");
        createProduct("Ball Pen (Blue)", 10.0, 300, "Stationery");
        createProduct("Whiteboard Marker", 25.0, 80, "Stationery");
        createProduct("USB Flash Drive 32GB", 450.0, 40, "Electronics");
        createProduct("HDMI Cable 1.5m", 199.0, 25, "Electronics");
        createProduct("Wireless Mouse", 599.0, 18, "Electronics");
        createProduct("Stapler", 120.0, 4, "Stationery");   // intentionally low stock, for the dashboard alert
        createProduct("A4 Paper Ream", 280.0, 60, "Stationery");
    }

    // =========================================================
    //  Products (inventory)
    // =========================================================

    static Product createProduct(String name, double price, int stock, String category) {
        String id = "P" + productSeq.incrementAndGet();
        Product p = new Product(id, name, price, stock, category);
        products.put(id, p);
        return p;
    }

    static Product getProduct(String id) {
        return products.get(id);
    }

    static List<Product> searchProducts(String search) {
        List<Product> result = new ArrayList<>();
        for (Product p : products.values()) {
            if (search != null && !search.isEmpty()
                    && !p.name.toLowerCase().contains(search.toLowerCase())
                    && !p.category.toLowerCase().contains(search.toLowerCase())) {
                continue;
            }
            result.add(p);
        }
        return result;
    }

    static Product updateProduct(String id, Map<String, String> fields) {
        Product p = products.get(id);
        if (p == null) return null;
        if (fields.containsKey("name")) p.name = fields.get("name");
        if (fields.containsKey("category")) p.category = fields.get("category");
        if (fields.containsKey("price")) {
            try { p.price = Double.parseDouble(fields.get("price")); } catch (Exception ignored) {}
        }
        if (fields.containsKey("stock")) {
            try { p.stock = Integer.parseInt(fields.get("stock")); } catch (Exception ignored) {}
        }
        return p;
    }

    static boolean deleteProduct(String id) {
        return products.remove(id) != null;
    }

    static String toJsonArray(List<Product> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            sb.append(list.get(i).toJson());
            if (i < list.size() - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    // =========================================================
    //  Billing
    //  This is the core of the whole project: turn a list of
    //  {productId, quantity} lines into a fully-computed invoice.
    // =========================================================

    static Bill createBill(String customerName, String customerPhone,
                            List<Map<String, String>> itemLines,
                            double discountPercent, double taxPercent) {

        if (itemLines == null || itemLines.isEmpty()) {
            throw new IllegalArgumentException("A bill needs at least one item");
        }

        // First pass: validate every line BEFORE changing any stock.
        // This avoids partially deducting stock and then failing halfway
        // through the bill on a later item.
        for (Map<String, String> line : itemLines) {
            String productId = line.get("productId");
            int qty = parseQty(line);
            Product p = products.get(productId);
            if (p == null) throw new IllegalArgumentException("Unknown product: " + productId);
            if (qty <= 0) throw new IllegalArgumentException("Quantity must be at least 1 for " + p.name);
            if (p.stock < qty) throw new IllegalArgumentException("Not enough stock for " + p.name + " (only " + p.stock + " left)");
        }

        // Second pass: everything validated, now actually deduct stock and build the line items.
        List<BillItem> billItems = new ArrayList<>();
        double subtotal = 0;
        for (Map<String, String> line : itemLines) {
            Product p = products.get(line.get("productId"));
            int qty = parseQty(line);
            p.stock -= qty;

            BillItem bi = new BillItem();
            bi.productId = p.id;
            bi.name = p.name;
            bi.price = p.price;
            bi.quantity = qty;
            bi.subtotal = round2(p.price * qty);

            billItems.add(bi);
            subtotal += bi.subtotal;
        }

        // Standard billing order: discount is applied to the subtotal
        // first, then tax is calculated on the discounted amount --
        // not on the original subtotal.
        subtotal = round2(subtotal);
        double discountAmount = round2(subtotal * (discountPercent / 100.0));
        double taxableAmount = round2(subtotal - discountAmount);
        double taxAmount = round2(taxableAmount * (taxPercent / 100.0));
        double grandTotal = round2(taxableAmount + taxAmount);

        Bill bill = new Bill();
        bill.id = "INV" + String.format("%05d", billSeq.incrementAndGet()); // e.g. INV00001
        bill.customerName = (customerName == null || customerName.isEmpty()) ? "Walk-in Customer" : customerName;
        bill.customerPhone = customerPhone == null ? "" : customerPhone;
        bill.items = billItems;
        bill.subtotal = subtotal;
        bill.discountPercent = discountPercent;
        bill.discountAmount = discountAmount;
        bill.taxPercent = taxPercent;
        bill.taxAmount = taxAmount;
        bill.grandTotal = grandTotal;
        bill.date = System.currentTimeMillis();

        bills.put(bill.id, bill);
        return bill;
    }

    private static int parseQty(Map<String, String> line) {
        try {
            return Integer.parseInt(line.getOrDefault("quantity", "1"));
        } catch (Exception e) {
            return 1;
        }
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    static Bill getBill(String id) {
        return bills.get(id);
    }

    static List<Bill> searchBills(String search) {
        List<Bill> result = new ArrayList<>();
        for (Bill b : bills.values()) {
            if (search != null && !search.isEmpty()
                    && !b.id.toLowerCase().contains(search.toLowerCase())
                    && !b.customerName.toLowerCase().contains(search.toLowerCase())) {
                continue;
            }
            result.add(b);
        }
        result.sort((a, b) -> Long.compare(b.date, a.date));
        return result;
    }

    static String billsToJsonArray(List<Bill> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            sb.append(list.get(i).toJson());
            if (i < list.size() - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    // =========================================================
    //  Dashboard stats
    // =========================================================

    static String dashboardJson() {
        double totalRevenue = 0;
        for (Bill b : bills.values()) totalRevenue += b.grandTotal;

        List<Product> lowStock = new ArrayList<>();
        for (Product p : products.values()) if (p.stock <= LOW_STOCK_THRESHOLD) lowStock.add(p);

        return "{"
            + "\"totalRevenue\":" + round2(totalRevenue) + ","
            + "\"totalBills\":" + bills.size() + ","
            + "\"totalProducts\":" + products.size() + ","
            + "\"lowStockCount\":" + lowStock.size() + ","
            + "\"lowStockItems\":" + toJsonArray(lowStock)
            + "}";
    }
}
