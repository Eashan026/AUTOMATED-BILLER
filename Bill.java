import java.util.List;

/**
 * A Bill is the final generated invoice: a snapshot of the items bought,
 * with discount applied first, then tax calculated on the discounted
 * amount -- the standard order real billing/POS systems use.
 */
public class Bill {
    public String id;              // e.g. "INV00001"
    public String customerName;
    public String customerPhone;
    public List<BillItem> items;
    public double subtotal;
    public double discountPercent;
    public double discountAmount;
    public double taxPercent;
    public double taxAmount;
    public double grandTotal;
    public long date;

    public String toJson() {
        StringBuilder itemsJson = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            itemsJson.append(items.get(i).toJson());
            if (i < items.size() - 1) itemsJson.append(",");
        }
        itemsJson.append("]");

        return "{"
            + "\"id\":\"" + id + "\","
            + "\"customerName\":\"" + Json.esc(customerName) + "\","
            + "\"customerPhone\":\"" + Json.esc(customerPhone) + "\","
            + "\"items\":" + itemsJson + ","
            + "\"subtotal\":" + subtotal + ","
            + "\"discountPercent\":" + discountPercent + ","
            + "\"discountAmount\":" + discountAmount + ","
            + "\"taxPercent\":" + taxPercent + ","
            + "\"taxAmount\":" + taxAmount + ","
            + "\"grandTotal\":" + grandTotal + ","
            + "\"date\":" + date
            + "}";
    }
}
