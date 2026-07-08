public class Product {
    public String id;
    public String name;
    public double price;
    public int stock;
    public String category;

    public Product(String id, String name, double price, int stock, String category) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.stock = stock;
        this.category = category;
    }

    public String toJson() {
        return "{"
            + "\"id\":\"" + id + "\","
            + "\"name\":\"" + Json.esc(name) + "\","
            + "\"price\":" + price + ","
            + "\"stock\":" + stock + ","
            + "\"category\":\"" + Json.esc(category) + "\""
            + "}";
    }
}
