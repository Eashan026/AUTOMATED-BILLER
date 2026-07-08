public class BillItem {
    public String productId;
    public String name;
    public double price;
    public int quantity;
    public double subtotal;

    public String toJson() {
        return "{"
            + "\"productId\":\"" + productId + "\","
            + "\"name\":\"" + Json.esc(name) + "\","
            + "\"price\":" + price + ","
            + "\"quantity\":" + quantity + ","
            + "\"subtotal\":" + subtotal
            + "}";
    }
}
