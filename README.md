INTERN ID 4628

# QuickBill — Automated Billing System

A working billing/invoicing system: manage inventory, ring up a bill by
picking products, get an automatically calculated + auto-numbered
invoice with discount and tax applied, print it, and search past bills.

## Tech stack (same approach as the earlier projects)

| Layer | Language | What it does |
|---|---|---|
| Interface | **HTML** + CSS | 5 pages: dashboard, inventory, new bill (billing counter), printable invoice, bill history |
| Client logic | **JavaScript** | `fetch()` calls to the backend, the live bill-cart total calculation, product search, and the printable invoice rendering |
| Server / backend | **Java** | A single dependency-free HTTP server (`com.sun.net.httpserver`, built into the JDK) that owns the inventory, computes every bill, and assigns invoice numbers automatically |

No frameworks, no Maven, no database — just a JDK.

## Project structure

```
quickbill/
├── frontend/
│   ├── index.html       -> dashboard (revenue, bill count, low-stock alerts)
│   ├── inventory.html   -> add/edit/delete products, view stock
│   ├── billing.html     -> the billing counter: pick products, set discount/tax, generate bill
│   ├── invoice.html     -> printable invoice view for a single bill
│   ├── history.html     -> search/browse past bills
│   ├── style.css        -> all styling, including a @media print stylesheet for invoices
│   └── app.js           -> all client-side JavaScript
└── backend/
    ├── Server.java            -> main() — wires up every route
    ├── Store.java               -> in-memory inventory + bills, all billing logic
    ├── Util.java                 -> shared HTTP helpers (send/read/query params)
    ├── Json.java                  -> hand-written JSON escape + parser (no library),
    │                                 including array-of-objects parsing for bill line items
    ├── Product.java, BillItem.java, Bill.java  -> data models
    ├── StaticFileHandler.java   -> serves the frontend files
    ├── ProductHandler.java       -> inventory CRUD API
    ├── BillHandler.java           -> generate a bill / bill history / single bill lookup
    └── DashboardHandler.java      -> summary stats endpoint
```

## How to run it

```bash
cd backend
javac *.java
java Server
```

Open **http://localhost:8080**. A small demo inventory (stationery +
electronics) is seeded automatically, including one item deliberately
low on stock so the dashboard alert has something to show.

## How the pieces fit together (for your viva)

**1. Frontend and backend only talk over plain HTTP JSON**, same as the
earlier projects — `app.js` has one `apiFetch()` helper every page uses.
There's no login this time: QuickBill is modelled as a single-counter
internal tool (like real POS software running at a shop till), not a
public multi-user site.

**2. The "automated" part lives in `Store.createBill()`.** Given a list
of `{productId, quantity}` lines plus a discount % and tax %, the server:
   - validates stock for *every* line first, before changing anything
     (so a bill never partially deducts stock and then fails halfway
     through — worth mentioning if asked about correctness),
   - deducts stock and builds each line item,
   - applies the **discount to the subtotal first**, then calculates
     **tax on the discounted amount** — the standard order real
     billing/POS systems use (tax should not be charged on money the
     customer didn't actually pay),
   - and assigns the next invoice number automatically using an
     `AtomicInteger` formatted as `INV00001`, `INV00002`, etc.

**3. Everything is stored in memory** in `Store.java` — a `Map` of
products (the inventory) and a `Map` of generated bills. No database.
This is the same pattern as the earlier projects: keeps the whole thing
dependency-free and every operation traceable to one static method.

**4. JSON is hand-rolled**, same as before, but `Json.java` here does
one more thing than in the marketplace project: `parseArrayOfObjects()`.
A bill request body has a nested array (`"items": [{...}, {...}]`), so
alongside the flat-object parser there's a second parser that splits
that array into its individual objects. The trick that makes both work
is that the shared `splitTopLevel()` helper tracks bracket depth
(`{`/`[` vs `}`/`]`), so it never splits on a comma that's actually
*inside* a nested object or array.

**5. The invoice page (`invoice.html`) is printable**, not just
viewable. It uses a `@media print` block in `style.css` that hides the
navbar and buttons (the `.no-print` class) and forces a white background
for the invoice sheet when the browser's print dialog opens via
`window.print()`. This is a real, simple technique worth knowing —
no PDF library, no server-side rendering, just CSS that only applies
when printing.

**6. Search is reused for two different things**: `Store.searchProducts()`
matches on name/category for the inventory and billing-counter product
picker, and `Store.searchBills()` matches on invoice number or customer
name for the history page — same pattern, two different collections.

## Possible follow-up questions to be ready for

- **"Why no login?"** — QuickBill is designed as a single-counter
  internal tool, not a public site; the marketplace project shows how
  auth (SHA-256 hashed passwords, Bearer tokens) could be bolted on the
  same way if multiple cashiers needed separate accounts.
- **"What stops a bill going through with insufficient stock?"** —
  `Store.createBill()`'s first validation pass, described above.
- **"Why discount before tax, not after?"** — Because tax should apply
  to what the customer is actually paying, not the pre-discount price;
  this is standard invoicing practice (and matches how GST/VAT is
  calculated in most real billing systems).
- **"Is the invoice a real PDF?"** — No, it's an HTML page styled for
  print via `@media print` and the browser's native print-to-PDF option;
  a true generated PDF would need a PDF library.
- **"What happens to bill history on restart?"** — Resets, since it's
  all in-memory; persistence (a file or real database) would be the
  natural next step, same limitation as the earlier two projects.
