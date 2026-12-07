"""
dsa_service.py
--------------
Python DSA Microservice (HTTP JSON API on port 5001).
Integrates PlantList, InventoryDictionary, WateringQueue, ActivityStack,
and Searching/Sorting algorithms into a live REST service consumed by both
the Java JDBC backend and the Web Frontend.
"""

from datetime import date, timedelta
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
import threading
import time
from typing import Any, Dict, List, Optional
from urllib.parse import parse_qs, urlparse

from .algorithms import (
    binary_search_by_id,
    binary_search_by_name,
    linear_search_plants,
    merge_sort_plants,
    quick_sort_plants,
)
from .data_structures import (
    ActivityStack,
    InventoryDictionary,
    PlantList,
    WateringQueue,
)


def _default_seed_plants() -> List[Dict[str, Any]]:
    today = date.today()
    return [
        {
            "plant_id": 1,
            "common_name": "Monstera Deliciosa",
            "scientific_name": "Monstera deliciosa",
            "category": "Tropical",
            "greenhouse_id": 1,
            "greenhouse_name": "Emerald Canopy Dome",
            "growth_stage": "Mature",
            "health_score": 96,
            "watering_frequency_days": 3,
            "water_amount_ml": 450,
            "last_watered_date": (today - timedelta(days=2)).isoformat(),
            "next_watering_date": (today + timedelta(days=1)).isoformat(),
        },
        {
            "plant_id": 2,
            "common_name": "Cherry Tomato",
            "scientific_name": "Solanum lycopersicum",
            "category": "Vegetable",
            "greenhouse_id": 2,
            "greenhouse_name": "Verdant Hydro Lab",
            "growth_stage": "Fruiting",
            "health_score": 92,
            "watering_frequency_days": 1,
            "water_amount_ml": 600,
            "last_watered_date": (today - timedelta(days=1)).isoformat(),
            "next_watering_date": today.isoformat(),
        },
        {
            "plant_id": 3,
            "common_name": "Sweet Basil",
            "scientific_name": "Ocimum basilicum",
            "category": "Herb",
            "greenhouse_id": 2,
            "greenhouse_name": "Verdant Hydro Lab",
            "growth_stage": "Vegetative",
            "health_score": 94,
            "watering_frequency_days": 1,
            "water_amount_ml": 250,
            "last_watered_date": (today - timedelta(days=1)).isoformat(),
            "next_watering_date": today.isoformat(),
        },
        {
            "plant_id": 10,
            "common_name": "Peace Lily",
            "scientific_name": "Spathiphyllum wallisii",
            "category": "Flower",
            "greenhouse_id": 3,
            "greenhouse_name": "Suncrest Flora House",
            "growth_stage": "Flowering",
            "health_score": 78,
            "watering_frequency_days": 2,
            "water_amount_ml": 320,
            "last_watered_date": (today - timedelta(days=3)).isoformat(),
            "next_watering_date": (today - timedelta(days=1)).isoformat(),
        },
    ]


def _default_seed_inventory() -> List[Dict[str, Any]]:
    return [
        {
            "item_id": 1,
            "sku": "SEED-TOM-01",
            "item_name": "Heirloom Tomato Seeds",
            "category": "Seeds",
            "quantity": 145,
            "unit": "packets",
            "reorder_level": 30,
            "unit_cost": 4.50,
            "supplier": "GreenValley Seeds Co.",
        },
        {
            "item_id": 2,
            "sku": "FERT-NPK-02",
            "item_name": "Organic NPK 10-10-10 Liquid",
            "category": "Fertilizer",
            "quantity": 18,
            "unit": "liters",
            "reorder_level": 20,
            "unit_cost": 18.75,
            "supplier": "BioGrow Nutrients",
        },
    ]


class GreenhouseDSAEngine:
    """Thread-safe coordinator holding all Python DSA structures."""

    def __init__(self, seed_defaults: bool = True) -> None:
        self._lock = threading.RLock()
        self.plant_list = PlantList(_default_seed_plants() if seed_defaults else [])
        self.inventory_dict = InventoryDictionary(_default_seed_inventory() if seed_defaults else [])
        self.watering_queue = WateringQueue()
        self.activity_stack = ActivityStack(max_size=150)

        if seed_defaults:
            self.watering_queue.build_from_plants(self.plant_list.to_list())
            self.activity_stack.push(
                action="SYSTEM_BOOT",
                category="DSA Engine",
                details="Initialized PlantList, InventoryDictionary, WateringQueue, and ActivityStack.",
                actor="Python DSA Service",
            )

    def sync_state(self, plants: Optional[List[Dict[str, Any]]] = None, inventory: Optional[List[Dict[str, Any]]] = None, source: str = "Java JDBC Backend") -> Dict[str, Any]:
        """Synchronize Python in-memory data structures with MySQL records from Java."""
        with self._lock:
            if plants is not None:
                self.plant_list.replace_all(plants)
                self.watering_queue.build_from_plants(plants)
            if inventory is not None:
                self.inventory_dict.replace_all(inventory)
            self.activity_stack.push(
                action="SYNC_DATA",
                category="Integration",
                details=f"Synced {len(self.plant_list)} plants and {len(self.inventory_dict)} inventory items from {source}.",
                actor=source,
            )
            return self.get_summary()

    def search_plants(self, query: str, algo: str = "linear", field: str = "all") -> Dict[str, Any]:
        """Execute Linear Search or Binary Search on PlantList."""
        with self._lock:
            records = self.plant_list.to_list()
            start = time.perf_counter()
            if algo == "binary_id":
                try:
                    target_id = int(query)
                except ValueError:
                    return {"error": "Binary search by ID requires an integer plant_id.", "results": []}
                res = binary_search_by_id(records, target_id)
                elapsed_ms = round((time.perf_counter() - start) * 1000, 4)
                results = [res["found"]] if res["found"] else []
                return {
                    "algorithm": res["algorithm"],
                    "comparisons": res["comparisons"],
                    "elapsed_ms": elapsed_ms,
                    "count": len(results),
                    "results": results,
                }
            elif algo == "binary_name":
                res = binary_search_by_name(records, query)
                elapsed_ms = round((time.perf_counter() - start) * 1000, 4)
                results = [res["found"]] if res["found"] else []
                return {
                    "algorithm": res["algorithm"],
                    "comparisons": res["comparisons"],
                    "elapsed_ms": elapsed_ms,
                    "count": len(results),
                    "results": results,
                }
            else:
                matches, comparisons = linear_search_plants(records, query, field=field)
                elapsed_ms = round((time.perf_counter() - start) * 1000, 4)
                return {
                    "algorithm": "Linear Search (O(n))",
                    "comparisons": comparisons,
                    "elapsed_ms": elapsed_ms,
                    "count": len(matches),
                    "results": matches,
                }

    def sort_plants(self, sort_by: str = "health_score", algo: str = "merge", order: str = "desc") -> Dict[str, Any]:
        """Execute Merge Sort or Quick Sort on PlantList."""
        with self._lock:
            records = self.plant_list.to_list()
            reverse = order.lower() == "desc"
            start = time.perf_counter()
            if algo.lower() == "quick":
                sorted_records = quick_sort_plants(records, key=sort_by, reverse=reverse)
                algo_label = "Quick Sort (O(n log n) avg)"
            else:
                sorted_records = merge_sort_plants(records, key=sort_by, reverse=reverse)
                algo_label = "Merge Sort (O(n log n))"
            elapsed_ms = round((time.perf_counter() - start) * 1000, 4)
            return {
                "algorithm": algo_label,
                "sort_by": sort_by,
                "order": order,
                "elapsed_ms": elapsed_ms,
                "count": len(sorted_records),
                "results": sorted_records,
            }

    def dequeue_watering(self, actor: str = "Operator") -> Optional[Dict[str, Any]]:
        """Process the next plant in the FIFO WateringQueue and push event to ActivityStack."""
        with self._lock:
            task = self.watering_queue.dequeue()
            if not task:
                return None

            plant = self.plant_list.get_by_id(task["plant_id"])
            today = date.today()
            freq = int(plant.get("watering_frequency_days", 2)) if plant else 2
            next_due = (today + timedelta(days=freq)).isoformat()
            if plant:
                self.plant_list.update_plant(
                    plant["plant_id"],
                    {
                        "last_watered_date": today.isoformat(),
                        "next_watering_date": next_due,
                    },
                )
            task["watered_on"] = today.isoformat()
            task["next_watering_date"] = next_due
            self.activity_stack.push(
                action="WATER_PLANT",
                category="Watering Queue (FIFO)",
                details=f"Watered '{task['common_name']}' ({task['water_amount_ml']} ml). Next due: {next_due}.",
                actor=actor,
            )
            return task

    def enqueue_watering(self, payload: Dict[str, Any]) -> Dict[str, Any]:
        """Add a plant watering task to the rear of the FIFO WateringQueue."""
        with self._lock:
            plant_id = int(payload["plant_id"])
            plant = self.plant_list.get_by_id(plant_id)
            task_data = {**(plant or {}), **payload, "plant_id": plant_id}
            entry = self.watering_queue.enqueue(task_data)
            self.activity_stack.push(
                action="ENQUEUE_WATERING",
                category="Watering Queue (FIFO)",
                details=f"Queued '{entry['common_name']}' ({entry['water_amount_ml']} ml) for watering.",
                actor=payload.get("actor", "Operator"),
            )
            return entry

    def get_summary(self) -> Dict[str, Any]:
        """Return metrics from all four Python data structures."""
        with self._lock:
            return {
                "service": "Python DSA Engine",
                "status": "running",
                "data_structures": {
                    "plant_list_size": len(self.plant_list),
                    "inventory_dict_size": len(self.inventory_dict),
                    "low_stock_count": len(self.inventory_dict.get_low_stock_items()),
                    "watering_queue_size": len(self.watering_queue),
                    "next_to_water": self.watering_queue.peek(),
                    "activity_stack_size": len(self.activity_stack),
                    "latest_activity": self.activity_stack.peek(),
                },
                "inventory_categories": self.inventory_dict.category_totals(),
            }


ENGINE = GreenhouseDSAEngine(seed_defaults=True)


class DSARequestHandler(BaseHTTPRequestHandler):
    """HTTP REST handler exposing the Python DSA Engine."""

    def _send_json(self, status_code: int, payload: Any) -> None:
        body = json.dumps(payload, indent=2, default=str).encode("utf-8")
        self.send_response(status_code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")
        self.end_headers()
        self.wfile.write(body)

    def _read_json_body(self) -> Dict[str, Any]:
        length = int(self.headers.get("Content-Length", 0))
        if length <= 0:
            return {}
        raw = self.rfile.read(length).decode("utf-8")
        return json.loads(raw) if raw.strip() else {}

    def log_message(self, format: str, *args: Any) -> None:
        # Clean concise server log
        print(f"[Python-DSA] {self.address_string()} - {format % args}")

    def do_OPTIONS(self) -> None:
        self._send_json(204, {})

    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/")
        qs = parse_qs(parsed.query)

        if path == "/api/dsa/health":
            self._send_json(200, {"status": "ok", "service": "Python DSA Engine"})
        elif path == "/api/dsa/summary":
            self._send_json(200, ENGINE.get_summary())
        elif path == "/api/dsa/plants":
            sort_by = qs.get("sort_by", ["plant_id"])[0]
            algo = qs.get("algo", ["merge"])[0]
            order = qs.get("order", ["asc"])[0]
            search = qs.get("search", [""])[0]
            search_algo = qs.get("search_algo", ["linear"])[0]
            field = qs.get("field", ["all"])[0]

            if search.strip():
                res = ENGINE.search_plants(search, algo=search_algo, field=field)
                self._send_json(200, res)
            else:
                res = ENGINE.sort_plants(sort_by=sort_by, algo=algo, order=order)
                self._send_json(200, res)
        elif path == "/api/dsa/plants/search":
            query = qs.get("q", [""])[0]
            algo = qs.get("algo", ["linear"])[0]
            field = qs.get("field", ["all"])[0]
            self._send_json(200, ENGINE.search_plants(query, algo=algo, field=field))
        elif path == "/api/dsa/plants/sort":
            sort_by = qs.get("sort_by", ["health_score"])[0]
            algo = qs.get("algo", ["merge"])[0]
            order = qs.get("order", ["desc"])[0]
            self._send_json(200, ENGINE.sort_plants(sort_by=sort_by, algo=algo, order=order))
        elif path == "/api/dsa/inventory":
            self._send_json(
                200,
                {
                    "structure": "InventoryDictionary (Hash Map O(1))",
                    "items": ENGINE.inventory_dict.to_list(),
                    "low_stock": ENGINE.inventory_dict.get_low_stock_items(),
                    "categories": ENGINE.inventory_dict.category_totals(),
                },
            )
        elif path == "/api/dsa/inventory/lookup":
            sku = qs.get("sku", [""])[0]
            item = ENGINE.inventory_dict.lookup_by_sku(sku)
            if item:
                self._send_json(200, {"found": True, "item": item, "complexity": "O(1) Hash Lookup"})
            else:
                self._send_json(404, {"found": False, "error": f"SKU '{sku}' not found"})
        elif path == "/api/dsa/inventory/low-stock":
            self._send_json(200, {"items": ENGINE.inventory_dict.get_low_stock_items()})
        elif path == "/api/dsa/watering-queue":
            self._send_json(
                200,
                {
                    "structure": "WateringQueue (FIFO Deque)",
                    "size": len(ENGINE.watering_queue),
                    "next_up": ENGINE.watering_queue.peek(),
                    "queue": ENGINE.watering_queue.to_list(),
                },
            )
        elif path == "/api/dsa/activity-stack":
            limit = int(qs.get("limit", ["25"])[0])
            self._send_json(
                200,
                {
                    "structure": "ActivityStack (LIFO Stack)",
                    "size": len(ENGINE.activity_stack),
                    "top": ENGINE.activity_stack.peek(),
                    "activities": ENGINE.activity_stack.get_recent(limit=limit),
                },
            )
        else:
            self._send_json(404, {"error": f"Unknown DSA endpoint: {path}"})

    def do_POST(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/")
        try:
            body = self._read_json_body()
        except json.JSONDecodeError as exc:
            self._send_json(400, {"error": f"Invalid JSON body: {exc}"})
            return

        if path == "/api/dsa/sync":
            summary = ENGINE.sync_state(
                plants=body.get("plants"),
                inventory=body.get("inventory"),
                source=body.get("source", "Java JDBC Backend"),
            )
            self._send_json(200, summary)
        elif path == "/api/dsa/watering-queue/enqueue":
            if "plant_id" not in body:
                self._send_json(400, {"error": "plant_id is required"})
                return
            entry = ENGINE.enqueue_watering(body)
            self._send_json(201, {"message": "Enqueued watering task", "task": entry, "queue": ENGINE.watering_queue.to_list()})
        elif path == "/api/dsa/watering-queue/dequeue":
            task = ENGINE.dequeue_watering(actor=body.get("actor", "Operator"))
            if not task:
                self._send_json(200, {"message": "Watering queue is empty", "task": None, "queue": []})
            else:
                self._send_json(200, {"message": "Dequeued & watered next plant", "task": task, "queue": ENGINE.watering_queue.to_list()})
        elif path == "/api/dsa/watering-queue/rebuild":
            ENGINE.watering_queue.build_from_plants(ENGINE.plant_list.to_list())
            ENGINE.activity_stack.push("REBUILD_QUEUE", "Watering Queue (FIFO)", "Rebuilt schedule from PlantList.", "Operator")
            self._send_json(200, {"queue": ENGINE.watering_queue.to_list()})
        elif path == "/api/dsa/activity-stack/push":
            entry = ENGINE.activity_stack.push(
                action=body.get("action", "LOG_EVENT"),
                category=body.get("category", "General"),
                details=body.get("details", ""),
                actor=body.get("actor", "Operator"),
            )
            self._send_json(201, {"entry": entry, "activities": ENGINE.activity_stack.get_recent(25)})
        elif path == "/api/dsa/activity-stack/pop":
            popped = ENGINE.activity_stack.pop()
            self._send_json(200, {"popped": popped, "activities": ENGINE.activity_stack.get_recent(25)})
        else:
            self._send_json(404, {"error": f"Unknown DSA endpoint: {path}"})


def run_server(host: str = "127.0.0.1", port: Optional[int] = None) -> None:
    listen_port = port or int(os.environ.get("DSA_PORT", "5001"))
    server = ThreadingHTTPServer((host, listen_port), DSARequestHandler)
    print(f"Python DSA Service running at http://{host}:{listen_port}")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nShutting down Python DSA Service...")
        server.server_close()


if __name__ == "__main__":
    run_server()
