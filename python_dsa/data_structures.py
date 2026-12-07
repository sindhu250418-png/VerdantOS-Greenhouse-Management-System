"""
data_structures.py
------------------
Subject: Data Structures Using Python
Implements core data structures (List, Dictionary, Queue, Stack) tailored for
Greenhouse Management System operations:
  1. PlantList           -> Dynamic List for storing & filtering plant records.
  2. InventoryDictionary -> Hash Map (dict) for O(1) SKU lookup & stock control.
  3. WateringQueue       -> FIFO Queue (deque) for plant watering schedules.
  4. ActivityStack       -> LIFO Stack for recent greenhouse logs & undo stack.
"""

from collections import deque
from datetime import datetime, date, timedelta
from typing import Any, Dict, List, Optional


class PlantList:
    """
    Dynamic List wrapper managing plant records in memory.

    Time Complexities:
      - append / add_plant: O(1) amortized
      - lookup by index:    O(1)
      - search / remove:    O(n)
    """

    def __init__(self, initial_plants: Optional[List[Dict[str, Any]]] = None) -> None:
        self._items: List[Dict[str, Any]] = []
        if initial_plants:
            for plant in initial_plants:
                self.add_plant(plant)

    def add_plant(self, plant: Dict[str, Any]) -> Dict[str, Any]:
        """Append a validated plant record to the list."""
        record = dict(plant)
        if "plant_id" not in record or record["plant_id"] is None:
            next_id = max((p.get("plant_id", 0) for p in self._items), default=0) + 1
            record["plant_id"] = next_id
        self._items.append(record)
        return record

    def get_by_id(self, plant_id: int) -> Optional[Dict[str, Any]]:
        """Retrieve a plant record by ID via sequential scan."""
        for plant in self._items:
            if int(plant.get("plant_id", -1)) == int(plant_id):
                return plant
        return None

    def update_plant(self, plant_id: int, updates: Dict[str, Any]) -> Optional[Dict[str, Any]]:
        """Update fields of an existing plant record in place."""
        for idx, plant in enumerate(self._items):
            if int(plant.get("plant_id", -1)) == int(plant_id):
                updated = {**plant, **updates, "plant_id": plant["plant_id"]}
                self._items[idx] = updated
                return updated
        return None

    def remove_plant(self, plant_id: int) -> Optional[Dict[str, Any]]:
        """Remove and return a plant record matching plant_id."""
        for idx, plant in enumerate(self._items):
            if int(plant.get("plant_id", -1)) == int(plant_id):
                return self._items.pop(idx)
        return None

    def filter_by(self, category: Optional[str] = None, greenhouse_id: Optional[int] = None) -> List[Dict[str, Any]]:
        """Return plants matching optional category and/or greenhouse_id filters."""
        results = self._items
        if category and category.lower() != "all":
            results = [p for p in results if str(p.get("category", "")).lower() == category.lower()]
        if greenhouse_id is not None:
            results = [p for p in results if p.get("greenhouse_id") == greenhouse_id]
        return list(results)

    def replace_all(self, plants: List[Dict[str, Any]]) -> None:
        """Replace internal list contents (used during Java/MySQL sync)."""
        self._items = [dict(p) for p in plants]

    def to_list(self) -> List[Dict[str, Any]]:
        """Return a shallow copy of all plant records."""
        return list(self._items)

    def __len__(self) -> int:
        return len(self._items)


class InventoryDictionary:
    """
    Hash-Map (Python dict) structure keyed by SKU for O(1) inventory operations.
    Maintains a secondary ID-to-SKU index for fast integer ID lookups.
    """

    def __init__(self, initial_items: Optional[List[Dict[str, Any]]] = None) -> None:
        self._by_sku: Dict[str, Dict[str, Any]] = {}
        self._id_to_sku: Dict[int, str] = {}
        if initial_items:
            for item in initial_items:
                self.upsert_item(item)

    def upsert_item(self, item: Dict[str, Any]) -> Dict[str, Any]:
        """Insert or update an inventory record in O(1) average time."""
        record = dict(item)
        sku = str(record.get("sku", "")).strip().upper()
        if not sku:
            raise ValueError("Inventory item must include a non-empty SKU.")
        record["sku"] = sku
        if "item_id" not in record or record["item_id"] is None:
            next_id = max(self._id_to_sku.keys(), default=0) + 1
            record["item_id"] = next_id
        self._by_sku[sku] = record
        self._id_to_sku[int(record["item_id"])] = sku
        return record

    def lookup_by_sku(self, sku: str) -> Optional[Dict[str, Any]]:
        """O(1) hash lookup by SKU."""
        return self._by_sku.get(sku.strip().upper())

    def lookup_by_id(self, item_id: int) -> Optional[Dict[str, Any]]:
        """O(1) lookup by item_id via secondary dictionary index."""
        sku = self._id_to_sku.get(int(item_id))
        return self._by_sku.get(sku) if sku else None

    def adjust_stock(self, sku: str, delta: int) -> Optional[Dict[str, Any]]:
        """Adjust quantity for an item; prevents negative stock."""
        item = self.lookup_by_sku(sku)
        if not item:
            return None
        new_qty = max(0, int(item.get("quantity", 0)) + int(delta))
        item["quantity"] = new_qty
        return item

    def remove_by_sku(self, sku: str) -> Optional[Dict[str, Any]]:
        """Delete an item by SKU in O(1) average time."""
        key = sku.strip().upper()
        removed = self._by_sku.pop(key, None)
        if removed and "item_id" in removed:
            self._id_to_sku.pop(int(removed["item_id"]), None)
        return removed

    def get_low_stock_items(self) -> List[Dict[str, Any]]:
        """Return all items whose quantity is at or below reorder_level."""
        return [
            item
            for item in self._by_sku.values()
            if int(item.get("quantity", 0)) <= int(item.get("reorder_level", 0))
        ]

    def category_totals(self) -> Dict[str, Dict[str, float]]:
        """Aggregate item count and total stock value per category using a dictionary."""
        summary: Dict[str, Dict[str, float]] = {}
        for item in self._by_sku.values():
            cat = str(item.get("category", "Other"))
            bucket = summary.setdefault(cat, {"count": 0, "total_quantity": 0, "total_value": 0.0})
            qty = int(item.get("quantity", 0))
            cost = float(item.get("unit_cost", 0.0))
            bucket["count"] += 1
            bucket["total_quantity"] += qty
            bucket["total_value"] = round(bucket["total_value"] + qty * cost, 2)
        return summary

    def replace_all(self, items: List[Dict[str, Any]]) -> None:
        """Replace dictionary contents cleanly during backend sync."""
        self._by_sku.clear()
        self._id_to_sku.clear()
        for item in items:
            self.upsert_item(item)

    def to_list(self) -> List[Dict[str, Any]]:
        """Return all inventory records as a list."""
        return list(self._by_sku.values())

    def __len__(self) -> int:
        return len(self._by_sku)


class WateringQueue:
    """
    FIFO Queue implemented with collections.deque for managing watering schedules.

    Time Complexities:
      - enqueue: O(1)
      - dequeue: O(1)
      - peek:    O(1)
    """

    def __init__(self) -> None:
        self._queue: deque = deque()

    def enqueue(self, task: Dict[str, Any]) -> Dict[str, Any]:
        """Add a watering task to the rear of the queue."""
        entry = {
            "plant_id": int(task["plant_id"]),
            "common_name": task.get("common_name", "Unknown Plant"),
            "greenhouse_id": task.get("greenhouse_id"),
            "greenhouse_name": task.get("greenhouse_name", "Main Greenhouse"),
            "water_amount_ml": int(task.get("water_amount_ml", 250)),
            "next_watering_date": str(task.get("next_watering_date", date.today().isoformat())),
            "priority": task.get("priority", self._compute_priority(task.get("next_watering_date"))),
            "enqueued_at": task.get("enqueued_at") or datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
        }
        # Avoid duplicate queued entries for the same plant_id
        for existing in self._queue:
            if existing["plant_id"] == entry["plant_id"]:
                existing.update(entry)
                return existing
        self._queue.append(entry)
        return entry

    def dequeue(self) -> Optional[Dict[str, Any]]:
        """Remove and return the front watering task (FIFO)."""
        if self.is_empty():
            return None
        return self._queue.popleft()

    def peek(self) -> Optional[Dict[str, Any]]:
        """Inspect the next plant due for watering without removing it."""
        return self._queue[0] if not self.is_empty() else None

    def remove_plant(self, plant_id: int) -> bool:
        """Remove a specific plant from the watering queue."""
        for idx, item in enumerate(self._queue):
            if int(item["plant_id"]) == int(plant_id):
                del self._queue[idx]
                return True
        return False

    def build_from_plants(self, plants: List[Dict[str, Any]]) -> None:
        """
        Populate the FIFO queue ordered by earliest next_watering_date so
        overdue and due-today plants sit at the front of the queue.
        """
        self._queue.clear()
        ordered = sorted(
            plants,
            key=lambda p: (str(p.get("next_watering_date", "9999-12-31")), int(p.get("plant_id", 0))),
        )
        for plant in ordered:
            self.enqueue(plant)

    @staticmethod
    def _compute_priority(next_date_str: Optional[str]) -> str:
        if not next_date_str:
            return "Normal"
        try:
            due = date.fromisoformat(str(next_date_str)[:10])
            today = date.today()
            if due < today:
                return "Overdue"
            if due == today:
                return "Due Today"
            if due <= today + timedelta(days=1):
                return "Upcoming"
            return "Scheduled"
        except ValueError:
            return "Normal"

    def is_empty(self) -> bool:
        return len(self._queue) == 0

    def to_list(self) -> List[Dict[str, Any]]:
        return list(self._queue)

    def __len__(self) -> int:
        return len(self._queue)


class ActivityStack:
    """
    LIFO Stack for tracking recent greenhouse activities and undoable actions.

    Time Complexities:
      - push: O(1)
      - pop:  O(1)
      - peek: O(1)
    """

    def __init__(self, max_size: int = 100) -> None:
        self._stack: List[Dict[str, Any]] = []
        self._max_size = max_size

    def push(self, action: str, category: str, details: str, actor: str = "System") -> Dict[str, Any]:
        """Push a new greenhouse activity event onto the top of the stack."""
        entry = {
            "id": len(self._stack) + 1,
            "action": action,
            "category": category,
            "details": details,
            "actor": actor,
            "timestamp": datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
        }
        if len(self._stack) >= self._max_size:
            self._stack.pop(0)
        self._stack.append(entry)
        return entry

    def pop(self) -> Optional[Dict[str, Any]]:
        """Pop and return the most recent activity from the top of the stack."""
        if self.is_empty():
            return None
        return self._stack.pop()

    def peek(self) -> Optional[Dict[str, Any]]:
        """View the most recent activity without popping it."""
        return self._stack[-1] if not self.is_empty() else None

    def get_recent(self, limit: int = 20) -> List[Dict[str, Any]]:
        """Return activities in LIFO order (top of stack first)."""
        return list(reversed(self._stack[-limit:]))

    def is_empty(self) -> bool:
        return len(self._stack) == 0

    def __len__(self) -> int:
        return len(self._stack)
