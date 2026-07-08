/* ===========================================================
   app.js
   All frontend logic. Talks to the Java backend purely over
   fetch() calls to plain HTTP JSON endpoints -- no auth in this
   project, since QuickBill is a single-counter internal tool.
   =========================================================== */

function formatDate(ts) {
  return new Date(Number(ts)).toLocaleString();
}

function money(n) {
  return 'Rs. ' + Number(n).toFixed(2);
}

async function apiFetch(path, method = 'GET', body = null) {
  const res = await fetch(path, {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.error || ('Request failed: ' + res.status));
  return data;
}

function setActiveNav(id) {
  const el = document.getElementById(id);
  if (el) el.classList.add('active');
}

/* ================================================================
   DASHBOARD (index.html)
   ================================================================ */
async function loadDashboard() {
  try {
    const stats = await apiFetch('/api/dashboard');
    document.getElementById('statRevenue').textContent = money(stats.totalRevenue);
    document.getElementById('statBills').textContent = stats.totalBills;
    document.getElementById('statProducts').textContent = stats.totalProducts;
    document.getElementById('statLowStock').textContent = stats.lowStockCount;

    const table = document.getElementById('lowStockTable');
    if (stats.lowStockItems.length === 0) {
      table.innerHTML = '<p class="empty-msg">All products are well stocked.</p>';
      return;
    }
    table.innerHTML = `
      <table class="data-table">
        <thead><tr><th>Product</th><th>Category</th><th>Stock Remaining</th></tr></thead>
        <tbody>
          ${stats.lowStockItems.map(p => `
            <tr><td>${p.name}</td><td>${p.category}</td><td class="low-stock">${p.stock} left</td></tr>
          `).join('')}
        </tbody>
      </table>`;
  } catch (err) {
    console.error(err);
  }
}

/* ================================================================
   INVENTORY (inventory.html)
   ================================================================ */
let editingProductId = null;

async function loadInventoryTable() {
  const table = document.getElementById('inventoryTable');
  const search = document.getElementById('searchBox')?.value || '';
  const params = new URLSearchParams();
  if (search) params.set('search', search);

  try {
    const products = await apiFetch('/api/products?' + params.toString());
    if (products.length === 0) {
      table.innerHTML = '<p class="empty-msg">No products found.</p>';
      return;
    }
    table.innerHTML = `
      <table class="data-table">
        <thead><tr><th>Name</th><th>Category</th><th>Price</th><th>Stock</th><th></th></tr></thead>
        <tbody>
          ${products.map(p => `
            <tr>
              <td>${p.name}</td>
              <td>${p.category}</td>
              <td>${money(p.price)}</td>
              <td class="${p.stock <= 5 ? 'low-stock' : ''}">${p.stock}</td>
              <td>
                <button class="btn-secondary" onclick="startEditProduct('${p.id}')">Edit</button>
                <button class="btn-danger" onclick="deleteProduct('${p.id}')">Delete</button>
              </td>
            </tr>`).join('')}
        </tbody>
      </table>`;
  } catch (err) {
    table.innerHTML = `<p class="empty-msg">${err.message}</p>`;
  }
}

async function startEditProduct(id) {
  const p = await apiFetch(`/api/products/${id}`);
  editingProductId = id;
  document.getElementById('pName').value = p.name;
  document.getElementById('pCategory').value = p.category;
  document.getElementById('pPrice').value = p.price;
  document.getElementById('pStock').value = p.stock;
  document.getElementById('productFormTitle').textContent = 'Edit Product';
  document.getElementById('productSubmitBtn').textContent = 'Update Product';
  document.getElementById('cancelEditBtn').style.display = 'inline-block';
  window.scrollTo({ top: 0, behavior: 'smooth' });
}

function cancelEditProduct() {
  editingProductId = null;
  document.getElementById('productForm').reset();
  document.getElementById('productFormTitle').textContent = 'Add a New Product';
  document.getElementById('productSubmitBtn').textContent = 'Add Product';
  document.getElementById('cancelEditBtn').style.display = 'none';
}

async function deleteProduct(id) {
  if (!confirm('Delete this product from inventory?')) return;
  await apiFetch(`/api/products/${id}`, 'DELETE');
  loadInventoryTable();
}

async function handleProductForm(e) {
  e.preventDefault();
  const statusEl = document.getElementById('productFormStatus');
  const payload = {
    name: document.getElementById('pName').value.trim(),
    category: document.getElementById('pCategory').value.trim() || 'General',
    price: document.getElementById('pPrice').value,
    stock: document.getElementById('pStock').value
  };

  try {
    if (editingProductId) {
      await apiFetch(`/api/products/${editingProductId}`, 'PUT', payload);
      statusEl.className = 'form-status ok';
      statusEl.textContent = 'Product updated!';
    } else {
      await apiFetch('/api/products', 'POST', payload);
      statusEl.className = 'form-status ok';
      statusEl.textContent = 'Product added!';
    }
    cancelEditProduct();
    loadInventoryTable();
  } catch (err) {
    statusEl.className = 'form-status err';
    statusEl.textContent = err.message;
  }
}

/* ================================================================
   BILLING (billing.html) -- create a new bill
   ================================================================ */
let currentBill = []; // [{productId, name, price, stock, quantity}]

async function loadProductPicker() {
  const list = document.getElementById('pickerList');
  const search = document.getElementById('pickerSearch')?.value || '';
  const params = new URLSearchParams();
  if (search) params.set('search', search);

  try {
    const products = await apiFetch('/api/products?' + params.toString());
    if (products.length === 0) {
      list.innerHTML = '<p class="empty-msg">No matching products.</p>';
      return;
    }
    list.innerHTML = products.map(p => `
      <div class="picker-row">
        <div class="picker-info">
          <span class="picker-name">${p.name}</span>
          <span class="picker-meta">${money(p.price)} &middot; ${p.stock} in stock</span>
        </div>
        <button class="btn-small" ${p.stock === 0 ? 'disabled' : ''}
          onclick='addItemToBill(${JSON.stringify({ id: p.id, name: p.name, price: p.price, stock: p.stock })})'>
          Add
        </button>
      </div>`).join('');
  } catch (err) {
    list.innerHTML = `<p class="empty-msg">${err.message}</p>`;
  }
}

function addItemToBill(product) {
  const existing = currentBill.find(i => i.productId === product.id);
  if (existing) {
    if (existing.quantity < product.stock) existing.quantity += 1;
  } else {
    currentBill.push({ productId: product.id, name: product.name, price: product.price, stock: product.stock, quantity: 1 });
  }
  renderBillCart();
}

function updateItemQty(productId, qty) {
  const item = currentBill.find(i => i.productId === productId);
  if (!item) return;
  qty = Math.max(1, Math.min(qty, item.stock));
  item.quantity = qty;
  renderBillCart();
}

function removeItemFromBill(productId) {
  currentBill = currentBill.filter(i => i.productId !== productId);
  renderBillCart();
}

function renderBillCart() {
  const cartEl = document.getElementById('cartLines');
  if (currentBill.length === 0) {
    cartEl.innerHTML = '<p class="empty-msg" style="margin:10px 0;">Cart is empty. Add products from the left.</p>';
  } else {
    cartEl.innerHTML = currentBill.map(i => `
      <div class="cart-line">
        <span class="cart-line-name">${i.name}</span>
        <input type="number" class="cart-qty-input" min="1" max="${i.stock}" value="${i.quantity}"
          onchange="updateItemQty('${i.productId}', parseInt(this.value) || 1)">
        <span class="cart-line-total">${money(i.price * i.quantity)}</span>
        <button class="btn-danger" onclick="removeItemFromBill('${i.productId}')">&times;</button>
      </div>`).join('');
  }
  computeTotals();
}

function computeTotals() {
  const subtotal = currentBill.reduce((sum, i) => sum + i.price * i.quantity, 0);
  const discountPercent = parseFloat(document.getElementById('discountPercent').value) || 0;
  const taxPercent = parseFloat(document.getElementById('taxPercent').value) || 0;

  const discountAmount = subtotal * (discountPercent / 100);
  const taxable = subtotal - discountAmount;
  const taxAmount = taxable * (taxPercent / 100);
  const grandTotal = taxable + taxAmount;

  document.getElementById('sumSubtotal').textContent = money(subtotal);
  document.getElementById('sumDiscount').textContent = '- ' + money(discountAmount);
  document.getElementById('sumTax').textContent = '+ ' + money(taxAmount);
  document.getElementById('sumGrandTotal').textContent = money(grandTotal);
}

async function generateBill() {
  const statusEl = document.getElementById('billStatus');
  if (currentBill.length === 0) {
    statusEl.className = 'form-status err';
    statusEl.textContent = 'Add at least one product to the cart first.';
    return;
  }

  const payload = {
    customerName: document.getElementById('customerName').value.trim(),
    customerPhone: document.getElementById('customerPhone').value.trim(),
    discountPercent: document.getElementById('discountPercent').value || '0',
    taxPercent: document.getElementById('taxPercent').value || '0',
    items: currentBill.map(i => ({ productId: i.productId, quantity: String(i.quantity) }))
  };

  try {
    const bill = await apiFetch('/api/bills', 'POST', payload);
    window.location.href = `invoice.html?id=${bill.id}`;
  } catch (err) {
    statusEl.className = 'form-status err';
    statusEl.textContent = err.message;
  }
}

/* ================================================================
   INVOICE (invoice.html) -- printable view of one bill
   ================================================================ */
async function loadInvoice() {
  const params = new URLSearchParams(window.location.search);
  const id = params.get('id');
  const container = document.getElementById('invoiceContainer');

  try {
    const bill = await apiFetch(`/api/bills/${id}`);
    document.title = bill.id + ' - QuickBill';

    document.getElementById('invNumber').textContent = bill.id;
    document.getElementById('invDate').textContent = formatDate(bill.date);
    document.getElementById('invCustomerName').textContent = bill.customerName;
    document.getElementById('invCustomerPhone').textContent = bill.customerPhone || '-';

    document.getElementById('invItemsBody').innerHTML = bill.items.map(i => `
      <tr>
        <td>${i.name}</td>
        <td>${i.quantity}</td>
        <td>${money(i.price)}</td>
        <td>${money(i.subtotal)}</td>
      </tr>`).join('');

    document.getElementById('invSubtotal').textContent = money(bill.subtotal);
    document.getElementById('invDiscount').textContent = `- ${money(bill.discountAmount)} (${bill.discountPercent}%)`;
    document.getElementById('invTax').textContent = `+ ${money(bill.taxAmount)} (${bill.taxPercent}%)`;
    document.getElementById('invGrandTotal').textContent = money(bill.grandTotal);

    container.style.display = 'block';
  } catch (err) {
    container.innerHTML = `<p class="empty-msg">${err.message}</p>`;
    container.style.display = 'block';
  }
}

/* ================================================================
   HISTORY (history.html)
   ================================================================ */
async function loadHistory() {
  const table = document.getElementById('historyTable');
  const search = document.getElementById('searchBox')?.value || '';
  const params = new URLSearchParams();
  if (search) params.set('search', search);

  try {
    const bills = await apiFetch('/api/bills?' + params.toString());
    if (bills.length === 0) {
      table.innerHTML = '<p class="empty-msg">No bills yet.</p>';
      return;
    }
    table.innerHTML = `
      <table class="data-table">
        <thead><tr><th>Invoice #</th><th>Customer</th><th>Date</th><th>Total</th><th></th></tr></thead>
        <tbody>
          ${bills.map(b => `
            <tr>
              <td>${b.id}</td>
              <td>${b.customerName}</td>
              <td>${formatDate(b.date)}</td>
              <td>${money(b.grandTotal)}</td>
              <td><a class="btn-small" style="text-decoration:none;" href="invoice.html?id=${b.id}">View</a></td>
            </tr>`).join('')}
        </tbody>
      </table>`;
  } catch (err) {
    table.innerHTML = `<p class="empty-msg">${err.message}</p>`;
  }
}
