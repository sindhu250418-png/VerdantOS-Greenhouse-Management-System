/* VerdantOS — Greenhouse Management System Frontend Controller */

const state = {
  greenhouses: [],
  plants: [],
  inventory: [],
  employees: [],
  maintenance: [],
  reports: null,
  wateringQueue: [],
  activityStack: [],
};

const TAB_META = {
  dashboard: ["Operations Dashboard", "Real-time overview powered by Java JDBC, MySQL & Python DSA"],
  plants: ["Plant Management", "MySQL CRUD via PlantDAO + Python Linear/Binary Search & Merge/Quick Sort"],
  inventory: ["Inventory Management", "MySQL CRUD via InventoryDAO + Python O(1) Hash Map SKU Lookup"],
  watering: ["Watering Schedule & Activity Stack", "Python FIFO Watering Queue & LIFO Activity Stack"],
  employees: ["Employee Management", "Staff directory, roles, shifts, and greenhouse assignments"],
  reports: ["Maintenance & Reports", "Maintenance operations, analytics, and exportable reports"],
};

document.addEventListener("DOMContentLoaded", () => {
  initNavigation();
  initClock();
  bindEvents();
  refreshAll();
});

function initNavigation() {
  const sidebar = document.getElementById("sidebar");
  document.getElementById("menu-toggle").addEventListener("click", () => {
    sidebar.classList.toggle("open");
  });

  document.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      const tab = btn.dataset.tab;
      document.querySelectorAll(".nav-btn").forEach((b) => b.classList.remove("active"));
      btn.classList.add("active");
      document.querySelectorAll(".tab-panel").forEach((p) => p.classList.remove("active"));
      document.getElementById(`tab-${tab}`).classList.add("active");

      const [title, sub] = TAB_META[tab];
      document.getElementById("page-title").textContent = title;
      document.getElementById("page-subtitle").textContent = sub;
      sidebar.classList.remove("open");

      if (tab === "watering") loadWateringAndActivity();
      if (tab === "reports") loadReportsAndMaintenance();
    });
  });
}

function initClock() {
  const el = document.getElementById("clock-display");
  const update = () => {
    el.textContent = new Date().toLocaleString();
  };
  update();
  setInterval(update, 1000);
}

function bindEvents() {
  document.getElementById("btn-refresh-all").addEventListener("click", refreshAll);

  // Dashboard / Greenhouses
  document.getElementById("btn-open-gh-modal").addEventListener("click", () => openGreenhouseModal());

  // Plants
  document.getElementById("btn-add-plant").addEventListener("click", () => openPlantModal());
  document.getElementById("btn-run-dsa-search").addEventListener("click", runPythonPlantSearch);
  document.getElementById("btn-reset-plant-search").addEventListener("click", () => {
    document.getElementById("plant-search-input").value = "";
    document.getElementById("dsa-metrics-bar").classList.add("hidden");
    renderPlantsTable(state.plants);
  });
  document.getElementById("btn-run-dsa-sort").addEventListener("click", runPythonPlantSort);
  document.getElementById("plant-category-filter").addEventListener("change", applyPlantCategoryFilter);

  // Inventory
  document.getElementById("btn-add-inventory").addEventListener("click", () => openInventoryModal());
  document.getElementById("btn-sku-lookup").addEventListener("click", runSkuLookup);
  document.getElementById("inv-filter-text").addEventListener("input", renderInventoryTable);
  document.getElementById("inv-category-filter").addEventListener("change", renderInventoryTable);
  document.getElementById("inv-low-only").addEventListener("change", renderInventoryTable);

  // Watering Queue & Activity Stack
  document.getElementById("btn-dequeue-water").addEventListener("click", processNextWatering);
  document.getElementById("btn-rebuild-queue").addEventListener("click", rebuildWateringQueue);
  document.getElementById("btn-push-activity").addEventListener("click", pushCustomActivity);
  document.getElementById("btn-pop-activity").addEventListener("click", popTopActivity);

  // Employees
  document.getElementById("btn-add-employee").addEventListener("click", () => openEmployeeModal());
  document.getElementById("emp-search-input").addEventListener("input", renderEmployeesTable);
  document.getElementById("emp-role-filter").addEventListener("change", renderEmployeesTable);

  // Maintenance & Reports
  document.getElementById("btn-add-maintenance").addEventListener("click", () => openMaintenanceModal());
  document.getElementById("btn-export-report").addEventListener("click", exportReportJson);

  // Modal close
  document.getElementById("modal-close").addEventListener("click", closeModal);
  document.getElementById("modal-backdrop").addEventListener("click", (e) => {
    if (e.target.id === "modal-backdrop") closeModal();
  });
}

async function apiFetch(url, options = {}) {
  const res = await fetch(url, {
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
    ...options,
  });
  const text = await res.text();
  let data = {};
  try {
    data = text ? JSON.parse(text) : {};
  } catch {
    data = { raw: text };
  }
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

async function refreshAll() {
  await checkHealth();
  await Promise.allSettled([
    loadDashboard(),
    loadPlants(),
    loadInventory(),
    loadEmployees(),
    loadReportsAndMaintenance(),
    loadWateringAndActivity(),
  ]);
}

async function checkHealth() {
  const javaEl = document.getElementById("status-java");
  const mysqlEl = document.getElementById("status-mysql");
  const pyEl = document.getElementById("status-python");
  const alertEl = document.getElementById("system-alert");

  try {
    const h = await apiFetch("/api/health");
    javaEl.textContent = "Online";
    javaEl.className = "badge badge-ok";

    if (h.mysql_connected) {
      mysqlEl.textContent = "Connected";
      mysqlEl.className = "badge badge-ok";
    } else {
      mysqlEl.textContent = "Disconnected";
      mysqlEl.className = "badge badge-danger";
    }

    if (h.python_dsa_online) {
      pyEl.textContent = "Online";
      pyEl.className = "badge badge-ok";
    } else {
      pyEl.textContent = "Offline";
      pyEl.className = "badge badge-warn";
    }

    const warnings = [];
    if (!h.mysql_connected) {
      warnings.push(`<strong>MySQL JDBC Unavailable:</strong> ${esc(h.mysql_jdbc)} — Ensure MySQL is running, <code>database.sql</code> is imported, and <code>mysql-connector-j.jar</code> is in <code>java_backend/lib/</code>.`);
    }
    if (!h.python_dsa_online) {
      warnings.push(`<strong>Python DSA Service Offline:</strong> Run <code>python -m python_dsa.dsa_service</code> (port 5001) to enable Search, Sort, Watering Queue &amp; Activity Stack.`);
    }

    if (warnings.length > 0) {
      alertEl.innerHTML = warnings.join("<br>");
      alertEl.classList.remove("hidden");
    } else {
      alertEl.classList.add("hidden");
    }
  } catch (err) {
    javaEl.textContent = "Offline";
    javaEl.className = "badge badge-danger";
    alertEl.innerHTML = `<strong>Backend Unreachable:</strong> ${esc(err.message)}`;
    alertEl.classList.remove("hidden");
  }
}

async function loadDashboard() {
  try {
    const data = await apiFetch("/api/dashboard");
    const s = data.stats;
    state.greenhouses = data.greenhouses || [];

    document.getElementById("kpi-plants").textContent = s.total_plants;
    document.getElementById("kpi-avg-health").textContent = `Avg health: ${s.average_health_score}%`;
    document.getElementById("kpi-watering").textContent = s.due_watering_count;
    document.getElementById("kpi-low-stock").textContent = s.low_stock_count;
    document.getElementById("kpi-inv-value").textContent = `Stock Value: $${s.total_inventory_value.toFixed(2)}`;
    document.getElementById("kpi-staff").textContent = `${s.active_employees} / ${s.total_greenhouses} Zones`;
    document.getElementById("kpi-maint-pending").textContent = `Pending Maint: ${s.pending_maintenance}`;

    renderGreenhouseCards(state.greenhouses);
    renderSchedulableAlerts(data.schedulable_alerts || []);
  } catch (err) {
    showToast(err.message, true);
  }
}

function renderGreenhouseCards(zones) {
  const container = document.getElementById("greenhouse-cards");
  if (!zones.length) {
    container.innerHTML = `<p class="muted">No greenhouse zones found.</p>`;
    return;
  }
  container.innerHTML = zones.map((z) => `
    <div class="zone-card">
      <div class="status-row">
        <h4>${esc(z.name)}</h4>
        <span class="badge ${z.status === "Active" ? "badge-ok" : "badge-warn"}">${esc(z.status)}</span>
      </div>
      <div class="muted">${esc(z.location)} • ${esc(z.climate_type)}</div>
      <div class="zone-stats">
        <span>🌡️ ${z.temperature_c}°C</span>
        <span>💧 ${z.humidity_pct}%</span>
        <span>📐 ${z.area_sqft} sqft</span>
      </div>
      <div class="btn-group" style="margin-top:10px;">
        <button class="btn btn-outline btn-sm" onclick="editGreenhouse(${z.greenhouse_id})">Edit</button>
        <button class="btn btn-danger btn-sm" onclick="deleteGreenhouse(${z.greenhouse_id})">Delete</button>
      </div>
    </div>
  `).join("");
}

function renderSchedulableAlerts(alerts) {
  const list = document.getElementById("schedulable-alerts-list");
  if (!alerts.length) {
    list.innerHTML = `<li class="feed-item">All watering and maintenance schedules are up to date.</li>`;
    return;
  }
  list.innerHTML = alerts.map((a) => `
    <li class="feed-item">
      <div class="feed-meta">
        <span><strong>${esc(a.entity_type)}</strong> • Due: ${esc(a.due_date)}</span>
        <span class="badge ${a.priority === "Overdue" || a.priority === "High" || a.priority === "Critical" ? "badge-danger" : "badge-warn"}">${esc(a.priority)}</span>
      </div>
      <div>${esc(a.summary)}</div>
    </li>
  `).join("");
}

// ---- PLANTS ----
async function loadPlants() {
  try {
    state.plants = await apiFetch("/api/plants");
    applyPlantCategoryFilter();
  } catch (err) {
    showToast(err.message, true);
  }
}

function applyPlantCategoryFilter() {
  const cat = document.getElementById("plant-category-filter").value;
  const filtered = cat === "All"
    ? state.plants
    : state.plants.filter((p) => p.category === cat);
  renderPlantsTable(filtered);
}

function renderPlantsTable(plants) {
  const tbody = document.getElementById("plants-tbody");
  if (!plants.length) {
    tbody.innerHTML = `<tr><td colspan="8" class="muted">No matching plant records found.</td></tr>`;
    return;
  }
  tbody.innerHTML = plants.map((p) => {
    const healthClass = p.health_score >= 85 ? "badge-ok" : p.health_score >= 70 ? "badge-warn" : "badge-danger";
    const prioClass = p.priority === "Overdue" ? "badge-danger" : p.priority === "Due Today" ? "badge-warn" : "badge-ok";
    return `
      <tr>
        <td>#${p.plant_id}</td>
        <td>
          <strong>${esc(p.common_name)}</strong><br>
          <span class="muted"><em>${esc(p.scientific_name)}</em></span>
        </td>
        <td>${esc(p.category)}</td>
        <td>${esc(p.greenhouse_name || "Unassigned")}</td>
        <td>${esc(p.growth_stage)}</td>
        <td><span class="badge ${healthClass}">${p.health_score}%</span></td>
        <td>
          ${esc(p.next_watering_date)}<br>
          <span class="badge ${prioClass}">${esc(p.priority || "Scheduled")}</span>
        </td>
        <td>
          <div class="btn-group">
            <button class="btn btn-secondary btn-sm" onclick="waterPlantNow(${p.plant_id})">💧 Water</button>
            <button class="btn btn-outline btn-sm" onclick="editPlant(${p.plant_id})">Edit</button>
            <button class="btn btn-danger btn-sm" onclick="deletePlant(${p.plant_id})">Delete</button>
          </div>
        </td>
      </tr>`;
  }).join("");
}

async function runPythonPlantSearch() {
  const q = document.getElementById("plant-search-input").value.trim();
  const algo = document.getElementById("plant-search-algo").value;
  const bar = document.getElementById("dsa-metrics-bar");
  if (!q) {
    renderPlantsTable(state.plants);
    bar.classList.add("hidden");
    return;
  }
  try {
    const res = await apiFetch(`/api/dsa/plants/search?q=${encodeURIComponent(q)}&algo=${encodeURIComponent(algo)}`);
    bar.innerHTML = `<strong>Python DSA:</strong> ${esc(res.algorithm)} • Found <strong>${res.count}</strong> record(s) in <strong>${res.comparisons}</strong> comparison(s) (${res.elapsed_ms} ms).`;
    bar.classList.remove("hidden");
    renderPlantsTable(res.results || []);
  } catch (err) {
    showToast(err.message, true);
  }
}

async function runPythonPlantSort() {
  const sortBy = document.getElementById("plant-sort-by").value;
  const algo = document.getElementById("plant-sort-algo").value;
  const order = document.getElementById("plant-sort-order").value;
  const bar = document.getElementById("dsa-metrics-bar");
  try {
    const res = await apiFetch(`/api/dsa/plants/sort?sort_by=${encodeURIComponent(sortBy)}&algo=${encodeURIComponent(algo)}&order=${encodeURIComponent(order)}`);
    bar.innerHTML = `<strong>Python DSA:</strong> Sorted ${res.count} records by <code>${esc(sortBy)}</code> (${esc(order)}) using <strong>${esc(res.algorithm)}</strong> in ${res.elapsed_ms} ms.`;
    bar.classList.remove("hidden");
    renderPlantsTable(res.results || []);
  } catch (err) {
    showToast(err.message, true);
  }
}

async function waterPlantNow(id) {
  try {
    await apiFetch(`/api/plants/${id}/water`, { method: "POST" });
    showToast("Plant watered & MySQL + Python DSA updated.");
    refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

async function deletePlant(id) {
  if (!confirm(`Delete plant #${id}?`)) return;
  try {
    await apiFetch(`/api/plants/${id}`, { method: "DELETE" });
    showToast("Plant deleted.");
    refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

// ---- INVENTORY ----
async function loadInventory() {
  try {
    state.inventory = await apiFetch("/api/inventory");
    renderInventoryTable();
  } catch (err) {
    showToast(err.message, true);
  }
}

function renderInventoryTable() {
  const q = document.getElementById("inv-filter-text").value.trim().toLowerCase();
  const cat = document.getElementById("inv-category-filter").value;
  const lowOnly = document.getElementById("inv-low-only").checked;

  const filtered = state.inventory.filter((item) => {
    if (cat !== "All" && item.category !== cat) return false;
    if (lowOnly && !item.low_stock) return false;
    if (q && !`${item.sku} ${item.item_name} ${item.supplier}`.toLowerCase().includes(q)) return false;
    return true;
  });

  const tbody = document.getElementById("inventory-tbody");
  if (!filtered.length) {
    tbody.innerHTML = `<tr><td colspan="9" class="muted">No inventory items match filters.</td></tr>`;
    return;
  }

  tbody.innerHTML = filtered.map((item) => `
    <tr>
      <td><code>${esc(item.sku)}</code></td>
      <td><strong>${esc(item.item_name)}</strong></td>
      <td>${esc(item.category)}</td>
      <td>${item.quantity} ${esc(item.unit)}</td>
      <td>${item.reorder_level} ${esc(item.unit)}</td>
      <td>$${Number(item.unit_cost).toFixed(2)}</td>
      <td>${esc(item.supplier)}</td>
      <td><span class="badge ${item.low_stock ? "badge-danger" : "badge-ok"}">${item.low_stock ? "Low Stock" : "In Stock"}</span></td>
      <td>
        <div class="btn-group">
          <button class="btn btn-outline btn-sm" onclick="editInventory(${item.item_id})">Edit</button>
          <button class="btn btn-danger btn-sm" onclick="deleteInventory(${item.item_id})">Delete</button>
        </div>
      </td>
    </tr>
  `).join("");
}

async function runSkuLookup() {
  const sku = document.getElementById("sku-lookup-input").value.trim();
  const box = document.getElementById("sku-lookup-result");
  if (!sku) return;
  try {
    const res = await apiFetch(`/api/dsa/inventory/lookup?sku=${encodeURIComponent(sku)}`);
    const item = res.item;
    box.innerHTML = `<strong>${esc(res.complexity)}:</strong> Found <strong>${esc(item.item_name)}</strong> (${item.quantity} ${esc(item.unit)}) — Supplier: ${esc(item.supplier || "N/A")}.`;
    box.classList.remove("hidden");
  } catch (err) {
    box.innerHTML = `<strong>SKU Lookup:</strong> ${esc(err.message)}`;
    box.classList.remove("hidden");
  }
}

async function deleteInventory(id) {
  if (!confirm(`Delete inventory item #${id}?`)) return;
  try {
    await apiFetch(`/api/inventory/${id}`, { method: "DELETE" });
    showToast("Inventory item deleted.");
    refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

// ---- WATERING QUEUE & ACTIVITY STACK ----
async function loadWateringAndActivity() {
  try {
    const [wq, st] = await Promise.all([
      apiFetch("/api/dsa/watering-queue"),
      apiFetch("/api/dsa/activity-stack?limit=25"),
    ]);
    state.wateringQueue = wq.queue || [];
    state.activityStack = st.activities || [];

    document.getElementById("kpi-queue-size").textContent = `FIFO Queue: ${wq.size || 0}`;
    renderWateringQueue(wq);
    renderActivityStacks(state.activityStack);
  } catch (err) {
    // Keep dashboard clean if Python DSA is offline
  }
}

function renderWateringQueue(wq) {
  const box = document.getElementById("next-watering-highlight");
  const next = wq.next_up;
  if (next) {
    box.innerHTML = `<strong>Next in FIFO Queue:</strong> ${esc(next.common_name)} (${next.water_amount_ml} ml) • Zone: ${esc(next.greenhouse_name || "Main")} • Due: <strong>${esc(next.next_watering_date)}</strong> [${esc(next.priority)}]`;
  } else {
    box.innerHTML = `<strong>Watering Queue Empty:</strong> Click "Rebuild Queue" to schedule plants.`;
  }

  const tbody = document.getElementById("watering-queue-tbody");
  if (!state.wateringQueue.length) {
    tbody.innerHTML = `<tr><td colspan="6" class="muted">Queue is empty.</td></tr>`;
    return;
  }
  tbody.innerHTML = state.wateringQueue.map((item, idx) => `
    <tr>
      <td>${idx + 1}</td>
      <td><strong>${esc(item.common_name)}</strong></td>
      <td>${esc(item.greenhouse_name || "Zone " + item.greenhouse_id)}</td>
      <td>${item.water_amount_ml} ml</td>
      <td>${esc(item.next_watering_date)}</td>
      <td><span class="badge ${item.priority === "Overdue" ? "badge-danger" : item.priority === "Due Today" ? "badge-warn" : "badge-ok"}">${esc(item.priority)}</span></td>
    </tr>
  `).join("");
}

function renderActivityStacks(activities) {
  const html = activities.length
    ? activities.map((a) => `
      <li class="feed-item">
        <div class="feed-meta">
          <span><strong>${esc(a.action)}</strong> • ${esc(a.category)}</span>
          <span>${esc(a.timestamp)} (${esc(a.actor)})</span>
        </div>
        <div>${esc(a.details)}</div>
      </li>`).join("")
    : `<li class="feed-item muted">Activity Stack is empty.</li>`;

  document.getElementById("dashboard-activity-list").innerHTML = html;
  document.getElementById("watering-activity-stack").innerHTML = html;
}

async function processNextWatering() {
  try {
    const res = await apiFetch("/api/watering/process-next", { method: "POST" });
    if (res.task) {
      showToast(`Watered ${res.task.common_name} (${res.task.water_amount_ml} ml)!`);
    } else {
      showToast("Watering queue is empty.");
    }
    refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

async function rebuildWateringQueue() {
  try {
    await apiFetch("/api/dsa/watering-queue/rebuild", { method: "POST", body: "{}" });
    showToast("FIFO Watering Queue rebuilt from PlantList.");
    loadWateringAndActivity();
  } catch (err) {
    showToast(err.message, true);
  }
}

async function pushCustomActivity() {
  const input = document.getElementById("custom-activity-input");
  const details = input.value.trim();
  if (!details) return;
  try {
    await apiFetch("/api/dsa/activity-stack/push", {
      method: "POST",
      body: JSON.stringify({ action: "OBSERVATION", category: "Manual Log", details, actor: "Operator" }),
    });
    input.value = "";
    showToast("Pushed activity onto LIFO Stack.");
    loadWateringAndActivity();
  } catch (err) {
    showToast(err.message, true);
  }
}

async function popTopActivity() {
  try {
    const res = await apiFetch("/api/dsa/activity-stack/pop", { method: "POST", body: "{}" });
    showToast(res.popped ? `Popped: ${res.popped.action}` : "Stack is already empty.");
    loadWateringAndActivity();
  } catch (err) {
    showToast(err.message, true);
  }
}

// ---- EMPLOYEES ----
async function loadEmployees() {
  try {
    state.employees = await apiFetch("/api/employees");
    renderEmployeesTable();
  } catch (err) {
    showToast(err.message, true);
  }
}

function renderEmployeesTable() {
  const q = document.getElementById("emp-search-input").value.trim().toLowerCase();
  const role = document.getElementById("emp-role-filter").value;

  const filtered = state.employees.filter((e) => {
    if (role !== "All" && e.role !== role) return false;
    if (q && !`${e.full_name} ${e.email} ${e.department}`.toLowerCase().includes(q)) return false;
    return true;
  });

  const tbody = document.getElementById("employees-tbody");
  if (!filtered.length) {
    tbody.innerHTML = `<tr><td colspan="9" class="muted">No employees found.</td></tr>`;
    return;
  }

  tbody.innerHTML = filtered.map((e) => `
    <tr>
      <td>#${e.employee_id}</td>
      <td><strong>${esc(e.full_name)}</strong></td>
      <td><span class="pill-tag">${esc(e.role)}</span></td>
      <td>${esc(e.department)}</td>
      <td>${esc(e.assigned_greenhouse_name || "Unassigned")}</td>
      <td>${esc(e.shift_timing)}</td>
      <td>${esc(e.email)}<br><span class="muted">${esc(e.phone)}</span></td>
      <td><span class="badge ${e.status === "Active" ? "badge-ok" : "badge-warn"}">${esc(e.status)}</span></td>
      <td>
        <div class="btn-group">
          <button class="btn btn-outline btn-sm" onclick="editEmployee(${e.employee_id})">Edit</button>
          <button class="btn btn-danger btn-sm" onclick="deleteEmployee(${e.employee_id})">Delete</button>
        </div>
      </td>
    </tr>
  `).join("");
}

async function deleteEmployee(id) {
  if (!confirm(`Delete employee #${id}?`)) return;
  try {
    await apiFetch(`/api/employees/${id}`, { method: "DELETE" });
    showToast("Employee removed.");
    refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

// ---- MAINTENANCE & REPORTS ----
async function loadReportsAndMaintenance() {
  try {
    const [maint, reports] = await Promise.all([
      apiFetch("/api/maintenance"),
      apiFetch("/api/reports"),
    ]);
    state.maintenance = maint;
    state.reports = reports;
    renderMaintenanceTable();
    renderReports(reports);
  } catch (err) {
    showToast(err.message, true);
  }
}

function renderMaintenanceTable() {
  const tbody = document.getElementById("maintenance-tbody");
  if (!state.maintenance.length) {
    tbody.innerHTML = `<tr><td colspan="10" class="muted">No maintenance tasks scheduled.</td></tr>`;
    return;
  }

  tbody.innerHTML = state.maintenance.map((m) => {
    const prioClass = m.priority === "Critical" || m.priority === "High" ? "badge-danger" : m.priority === "Medium" ? "badge-warn" : "badge-ok";
    const statusClass = m.status === "Completed" ? "badge-ok" : m.status === "In Progress" ? "badge-warn" : "badge-muted";
    return `
      <tr>
        <td>#${m.maintenance_id}</td>
        <td><strong>${esc(m.task_title)}</strong></td>
        <td>${esc(m.task_type)}</td>
        <td>${esc(m.greenhouse_name || "All")}</td>
        <td>${esc(m.employee_name || "Unassigned")}</td>
        <td><span class="badge ${prioClass}">${esc(m.priority)}</span></td>
        <td>${esc(m.scheduled_date)}</td>
        <td>$${Number(m.cost).toFixed(2)}</td>
        <td><span class="badge ${statusClass}">${esc(m.status)}</span></td>
        <td>
          <div class="btn-group">
            ${m.status !== "Completed" ? `<button class="btn btn-secondary btn-sm" onclick="completeMaintenance(${m.maintenance_id})">✓ Done</button>` : ""}
            <button class="btn btn-outline btn-sm" onclick="editMaintenance(${m.maintenance_id})">Edit</button>
            <button class="btn btn-danger btn-sm" onclick="deleteMaintenance(${m.maintenance_id})">Delete</button>
          </div>
        </td>
      </tr>`;
  }).join("");
}

function renderReports(reports) {
  const cats = reports.plants_by_category || {};
  const maxCount = Math.max(1, ...Object.values(cats));
  const barsEl = document.getElementById("category-bars");
  const entries = Object.entries(cats);

  barsEl.innerHTML = entries.length
    ? entries.map(([cat, count]) => `
      <div class="bar-row">
        <span>${esc(cat)}</span>
        <div class="bar-track"><div class="bar-fill" style="width:${(count / maxCount) * 100}%"></div></div>
        <strong>${count}</strong>
      </div>`).join("")
    : `<p class="muted">No plant data available.</p>`;

  const ghBody = document.getElementById("report-gh-tbody");
  const zones = reports.greenhouse_breakdown || [];
  ghBody.innerHTML = zones.map((z) => `
    <tr>
      <td><strong>${esc(z.name)}</strong></td>
      <td>${esc(z.climate_type)}</td>
      <td>${z.temperature_c}°C</td>
      <td>${z.humidity_pct}%</td>
      <td>${z.plant_count}</td>
      <td>${z.avg_health}%</td>
    </tr>
  `).join("");
}

async function completeMaintenance(id) {
  try {
    await apiFetch(`/api/maintenance/${id}`, {
      method: "PUT",
      body: JSON.stringify({ status: "Completed" }),
    });
    showToast("Maintenance marked completed.");
    refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

async function deleteMaintenance(id) {
  if (!confirm(`Delete maintenance task #${id}?`)) return;
  try {
    await apiFetch(`/api/maintenance/${id}`, { method: "DELETE" });
    showToast("Maintenance task deleted.");
    refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

function exportReportJson() {
  if (!state.reports) return;
  const blob = new Blob([JSON.stringify(state.reports, null, 2)], { type: "application/json" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `greenhouse_report_${new Date().toISOString().slice(0, 10)}.json`;
  a.click();
}

// ---- DYNAMIC CRUD MODALS ----
function openModal(title, fieldsHtml, onSubmit) {
  document.getElementById("modal-title").textContent = title;
  const form = document.getElementById("modal-form");
  form.innerHTML = `${fieldsHtml}
    <div class="modal-actions">
      <button type="button" class="btn btn-outline" onclick="closeModal()">Cancel</button>
      <button type="submit" class="btn btn-primary">Save Record</button>
    </div>`;
  form.onsubmit = async (e) => {
    e.preventDefault();
    const formData = Object.fromEntries(new FormData(form).entries());
    try {
      await onSubmit(formData);
      closeModal();
      refreshAll();
    } catch (err) {
      showToast(err.message, true);
    }
  };
  document.getElementById("modal-backdrop").classList.remove("hidden");
}

function closeModal() {
  document.getElementById("modal-backdrop").classList.add("hidden");
}

function greenhouseOptions(selectedId) {
  return `<option value="">-- Unassigned --</option>` +
    state.greenhouses.map((g) => `<option value="${g.greenhouse_id}" ${String(g.greenhouse_id) === String(selectedId) ? "selected" : ""}>${esc(g.name)}</option>`).join("");
}

function employeeOptions(selectedId) {
  return `<option value="">-- Unassigned --</option>` +
    state.employees.map((e) => `<option value="${e.employee_id}" ${String(e.employee_id) === String(selectedId) ? "selected" : ""}>${esc(e.full_name)}</option>`).join("");
}

function openGreenhouseModal(gh = null) {
  const isEdit = Boolean(gh);
  openModal(isEdit ? "Edit Greenhouse Zone" : "Add Greenhouse Zone", `
    <div class="form-field"><label>Zone Name</label><input name="name" required value="${esc(gh?.name || "")}" /></div>
    <div class="form-field"><label>Location</label><input name="location" required value="${esc(gh?.location || "")}" /></div>
    <div class="form-field"><label>Area (sq ft)</label><input type="number" step="0.1" name="area_sqft" required value="${gh?.area_sqft ?? 1500}" /></div>
    <div class="form-field"><label>Temperature (°C)</label><input type="number" step="0.1" name="temperature_c" required value="${gh?.temperature_c ?? 24}" /></div>
    <div class="form-field"><label>Humidity (%)</label><input type="number" step="0.1" name="humidity_pct" required value="${gh?.humidity_pct ?? 65}" /></div>
    <div class="form-field"><label>Climate Type</label>
      <select name="climate_type">${["Tropical", "Temperate", "Arid", "Mediterranean", "Hydroponic"].map((c) => `<option ${gh?.climate_type === c ? "selected" : ""}>${c}</option>`).join("")}</select>
    </div>
    <div class="form-field full"><label>Status</label>
      <select name="status">${["Active", "Maintenance", "Inactive"].map((s) => `<option ${gh?.status === s ? "selected" : ""}>${s}</option>`).join("")}</select>
    </div>
  `, async (data) => {
    await apiFetch(isEdit ? `/api/greenhouses/${gh.greenhouse_id}` : "/api/greenhouses", {
      method: isEdit ? "PUT" : "POST",
      body: JSON.stringify(data),
    });
    showToast(isEdit ? "Greenhouse updated." : "Greenhouse created.");
  });
}
window.editGreenhouse = (id) => openGreenhouseModal(state.greenhouses.find((g) => g.greenhouse_id === id));
window.deleteGreenhouse = async (id) => {
  if (!confirm(`Delete greenhouse #${id}?`)) return;
  try {
    await apiFetch(`/api/greenhouses/${id}`, { method: "DELETE" });
    showToast("Greenhouse deleted.");
    refreshAll();
  } catch (err) {
    showToast(err.message, true);
  }
};

function openPlantModal(p = null) {
  const isEdit = Boolean(p);
  const today = new Date().toISOString().slice(0, 10);
  openModal(isEdit ? "Edit Plant Record" : "Add New Plant", `
    <div class="form-field"><label>Common Name</label><input name="common_name" required value="${esc(p?.common_name || "")}" /></div>
    <div class="form-field"><label>Scientific Name</label><input name="scientific_name" required value="${esc(p?.scientific_name || "")}" /></div>
    <div class="form-field"><label>Category</label>
      <select name="category">${["Vegetable", "Herb", "Flower", "Succulent", "Tropical", "Fruit"].map((c) => `<option ${p?.category === c ? "selected" : ""}>${c}</option>`).join("")}</select>
    </div>
    <div class="form-field"><label>Greenhouse Zone</label><select name="greenhouse_id">${greenhouseOptions(p?.greenhouse_id)}</select></div>
    <div class="form-field"><label>Growth Stage</label>
      <select name="growth_stage">${["Seedling", "Vegetative", "Flowering", "Fruiting", "Mature", "Dormant"].map((s) => `<option ${p?.growth_stage === s ? "selected" : ""}>${s}</option>`).join("")}</select>
    </div>
    <div class="form-field"><label>Health Score (0-100)</label><input type="number" min="0" max="100" name="health_score" required value="${p?.health_score ?? 90}" /></div>
    <div class="form-field"><label>Watering Freq (Days)</label><input type="number" min="1" name="watering_frequency_days" required value="${p?.watering_frequency_days ?? 2}" /></div>
    <div class="form-field"><label>Water Amount (ml)</label><input type="number" min="10" name="water_amount_ml" required value="${p?.water_amount_ml ?? 250}" /></div>
    <div class="form-field"><label>Last Watered</label><input type="date" name="last_watered_date" required value="${p?.last_watered_date || today}" /></div>
    <div class="form-field"><label>Planted Date</label><input type="date" name="planted_date" required value="${p?.planted_date || today}" /></div>
    <div class="form-field full"><label>Notes</label><input name="notes" value="${esc(p?.notes || "")}" /></div>
  `, async (data) => {
    await apiFetch(isEdit ? `/api/plants/${p.plant_id}` : "/api/plants", {
      method: isEdit ? "PUT" : "POST",
      body: JSON.stringify(data),
    });
    showToast(isEdit ? "Plant updated." : "Plant added to MySQL & Python DSA.");
  });
}
window.editPlant = (id) => openPlantModal(state.plants.find((p) => p.plant_id === id));
window.deletePlant = deletePlant;
window.waterPlantNow = waterPlantNow;

function openInventoryModal(item = null) {
  const isEdit = Boolean(item);
  const today = new Date().toISOString().slice(0, 10);
  openModal(isEdit ? "Edit Inventory Item" : "Add Inventory Item", `
    <div class="form-field"><label>SKU</label><input name="sku" required value="${esc(item?.sku || "")}" /></div>
    <div class="form-field"><label>Item Name</label><input name="item_name" required value="${esc(item?.item_name || "")}" /></div>
    <div class="form-field"><label>Category</label>
      <select name="category">${["Seeds", "Fertilizer", "Soil", "Pesticide", "Tools", "Sensors", "Irrigation"].map((c) => `<option ${item?.category === c ? "selected" : ""}>${c}</option>`).join("")}</select>
    </div>
    <div class="form-field"><label>Quantity</label><input type="number" min="0" name="quantity" required value="${item?.quantity ?? 10}" /></div>
    <div class="form-field"><label>Unit</label><input name="unit" required value="${esc(item?.unit || "units")}" /></div>
    <div class="form-field"><label>Reorder Level</label><input type="number" min="0" name="reorder_level" required value="${item?.reorder_level ?? 10}" /></div>
    <div class="form-field"><label>Unit Cost ($)</label><input type="number" step="0.01" min="0" name="unit_cost" required value="${item?.unit_cost ?? 10.0}" /></div>
    <div class="form-field"><label>Supplier</label><input name="supplier" required value="${esc(item?.supplier || "")}" /></div>
    <div class="form-field"><label>Greenhouse</label><select name="greenhouse_id">${greenhouseOptions(item?.greenhouse_id)}</select></div>
    <div class="form-field"><label>Last Restocked</label><input type="date" name="last_restocked" required value="${item?.last_restocked || today}" /></div>
  `, async (data) => {
    await apiFetch(isEdit ? `/api/inventory/${item.item_id}` : "/api/inventory", {
      method: isEdit ? "PUT" : "POST",
      body: JSON.stringify(data),
    });
    showToast(isEdit ? "Inventory updated." : "Inventory item added.");
  });
}
window.editInventory = (id) => openInventoryModal(state.inventory.find((i) => i.item_id === id));
window.deleteInventory = deleteInventory;

function openEmployeeModal(emp = null) {
  const isEdit = Boolean(emp);
  const today = new Date().toISOString().slice(0, 10);
  openModal(isEdit ? "Edit Employee" : "Add Employee", `
    <div class="form-field"><label>Full Name</label><input name="full_name" required value="${esc(emp?.full_name || "")}" /></div>
    <div class="form-field"><label>Role</label>
      <select name="role">${["Botanist", "Technician", "Caretaker", "Supervisor", "Manager"].map((r) => `<option ${emp?.role === r ? "selected" : ""}>${r}</option>`).join("")}</select>
    </div>
    <div class="form-field"><label>Department</label><input name="department" required value="${esc(emp?.department || "Operations")}" /></div>
    <div class="form-field"><label>Email</label><input type="email" name="email" required value="${esc(emp?.email || "")}" /></div>
    <div class="form-field"><label>Phone</label><input name="phone" required value="${esc(emp?.phone || "")}" /></div>
    <div class="form-field"><label>Assigned Zone</label><select name="assigned_greenhouse_id">${greenhouseOptions(emp?.assigned_greenhouse_id)}</select></div>
    <div class="form-field"><label>Shift Timing</label><input name="shift_timing" required value="${esc(emp?.shift_timing || "Morning (07:00 - 15:00)")}" /></div>
    <div class="form-field"><label>Hire Date</label><input type="date" name="hire_date" required value="${emp?.hire_date || today}" /></div>
    <div class="form-field full"><label>Status</label>
      <select name="status">${["Active", "On Leave", "Inactive"].map((s) => `<option ${emp?.status === s ? "selected" : ""}>${s}</option>`).join("")}</select>
    </div>
  `, async (data) => {
    await apiFetch(isEdit ? `/api/employees/${emp.employee_id}` : "/api/employees", {
      method: isEdit ? "PUT" : "POST",
      body: JSON.stringify(data),
    });
    showToast(isEdit ? "Employee updated." : "Employee added.");
  });
}
window.editEmployee = (id) => openEmployeeModal(state.employees.find((e) => e.employee_id === id));
window.deleteEmployee = deleteEmployee;

function openMaintenanceModal(m = null) {
  const isEdit = Boolean(m);
  const today = new Date().toISOString().slice(0, 10);
  openModal(isEdit ? "Edit Maintenance Task" : "Schedule Maintenance", `
    <div class="form-field full"><label>Task Title</label><input name="task_title" required value="${esc(m?.task_title || "")}" /></div>
    <div class="form-field"><label>Task Type</label>
      <select name="task_type">${["Irrigation", "HVAC", "Pest Control", "Structural", "Sensor Calibration", "Sanitation"].map((t) => `<option ${m?.task_type === t ? "selected" : ""}>${t}</option>`).join("")}</select>
    </div>
    <div class="form-field"><label>Priority</label>
      <select name="priority">${["Low", "Medium", "High", "Critical"].map((p) => `<option ${m?.priority === p ? "selected" : ""}>${p}</option>`).join("")}</select>
    </div>
    <div class="form-field"><label>Greenhouse</label><select name="greenhouse_id">${greenhouseOptions(m?.greenhouse_id)}</select></div>
    <div class="form-field"><label>Assigned Staff</label><select name="employee_id">${employeeOptions(m?.employee_id)}</select></div>
    <div class="form-field"><label>Scheduled Date</label><input type="date" name="scheduled_date" required value="${m?.scheduled_date || today}" /></div>
    <div class="form-field"><label>Cost ($)</label><input type="number" step="0.01" min="0" name="cost" required value="${m?.cost ?? 0}" /></div>
    <div class="form-field full"><label>Status</label>
      <select name="status">${["Pending", "In Progress", "Completed", "Cancelled"].map((s) => `<option ${m?.status === s ? "selected" : ""}>${s}</option>`).join("")}</select>
    </div>
    <div class="form-field full"><label>Notes</label><input name="notes" value="${esc(m?.notes || "")}" /></div>
  `, async (data) => {
    await apiFetch(isEdit ? `/api/maintenance/${m.maintenance_id}` : "/api/maintenance", {
      method: isEdit ? "PUT" : "POST",
      body: JSON.stringify(data),
    });
    showToast(isEdit ? "Maintenance updated." : "Maintenance scheduled.");
  });
}
window.editMaintenance = (id) => openMaintenanceModal(state.maintenance.find((m) => m.maintenance_id === id));
window.completeMaintenance = completeMaintenance;
window.deleteMaintenance = deleteMaintenance;

function showToast(msg, isError = false) {
  const container = document.getElementById("toast-container");
  const toast = document.createElement("div");
  toast.className = `toast ${isError ? "error" : ""}`;
  toast.textContent = msg;
  container.appendChild(toast);
  setTimeout(() => toast.remove(), 3800);
}

function esc(val) {
  return String(val ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}
