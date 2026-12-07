"""
test_dsa.py
-----------
Unit tests verifying Python Data Structures (List, Dictionary, Queue, Stack)
and Searching/Sorting Algorithms (Linear Search, Binary Search, Merge Sort, Quick Sort).
"""

import unittest
from datetime import date, timedelta

from python_dsa.data_structures import (
    ActivityStack,
    InventoryDictionary,
    PlantList,
    WateringQueue,
)
from python_dsa.algorithms import (
    binary_search_by_id,
    binary_search_by_name,
    linear_search_plants,
    merge_sort_plants,
    quick_sort_plants,
)
from python_dsa.dsa_service import GreenhouseDSAEngine


class TestPythonDataStructures(unittest.TestCase):
    def setUp(self) -> None:
        today = date.today()
        self.sample_plants = [
            {"plant_id": 5, "common_name": "Lavender", "category": "Herb", "health_score": 91, "next_watering_date": (today + timedelta(days=2)).isoformat(), "water_amount_ml": 300},
            {"plant_id": 1, "common_name": "Aloe Vera", "category": "Succulent", "health_score": 98, "next_watering_date": (today + timedelta(days=5)).isoformat(), "water_amount_ml": 150},
            {"plant_id": 3, "common_name": "Sweet Basil", "category": "Herb", "health_score": 85, "next_watering_date": today.isoformat(), "water_amount_ml": 250},
            {"plant_id": 2, "common_name": "Peace Lily", "category": "Flower", "health_score": 78, "next_watering_date": (today - timedelta(days=1)).isoformat(), "water_amount_ml": 320},
        ]

    def test_plant_list_crud_and_filter(self) -> None:
        plist = PlantList(self.sample_plants)
        self.assertEqual(len(plist), 4)
        added = plist.add_plant({"common_name": "Rosemary", "category": "Herb", "health_score": 88})
        self.assertEqual(added["plant_id"], 6)
        self.assertEqual(len(plist.filter_by(category="Herb")), 3)
        updated = plist.update_plant(6, {"health_score": 95})
        self.assertEqual(updated["health_score"], 95)
        removed = plist.remove_plant(6)
        self.assertIsNotNone(removed)
        self.assertEqual(len(plist), 4)

    def test_inventory_dictionary_o1_operations(self) -> None:
        inv = InventoryDictionary([
            {"item_id": 1, "sku": "seed-01", "item_name": "Tomato Seeds", "category": "Seeds", "quantity": 5, "reorder_level": 10, "unit_cost": 4.0},
            {"item_id": 2, "sku": "fert-02", "item_name": "NPK", "category": "Fertilizer", "quantity": 25, "reorder_level": 10, "unit_cost": 15.0},
        ])
        self.assertEqual(inv.lookup_by_sku("SEED-01")["item_name"], "Tomato Seeds")
        self.assertEqual(inv.lookup_by_id(2)["sku"], "FERT-02")
        self.assertEqual(len(inv.get_low_stock_items()), 1)
        inv.adjust_stock("SEED-01", 10)
        self.assertEqual(len(inv.get_low_stock_items()), 0)

    def test_watering_queue_fifo(self) -> None:
        wq = WateringQueue()
        wq.build_from_plants(self.sample_plants)
        self.assertEqual(len(wq), 4)
        first = wq.dequeue()
        self.assertEqual(first["common_name"], "Peace Lily")
        second = wq.peek()
        self.assertEqual(second["common_name"], "Sweet Basil")

    def test_activity_stack_lifo(self) -> None:
        stack = ActivityStack(max_size=3)
        stack.push("A1", "Plant", "First")
        stack.push("A2", "Plant", "Second")
        stack.push("A3", "Plant", "Third")
        self.assertEqual(stack.peek()["action"], "A3")
        popped = stack.pop()
        self.assertEqual(popped["action"], "A3")
        self.assertEqual(stack.peek()["action"], "A2")

    def test_searching_and_sorting_algorithms(self) -> None:
        # Merge sort by health_score descending
        sorted_health = merge_sort_plants(self.sample_plants, key="health_score", reverse=True)
        self.assertEqual([p["health_score"] for p in sorted_health], [98, 91, 85, 78])

        # Quick sort by common_name ascending
        sorted_names = quick_sort_plants(self.sample_plants, key="common_name", reverse=False)
        self.assertEqual([p["common_name"] for p in sorted_names], ["Aloe Vera", "Lavender", "Peace Lily", "Sweet Basil"])

        # Linear search
        matches, comparisons = linear_search_plants(self.sample_plants, "herb", field="category")
        self.assertEqual(len(matches), 2)
        self.assertEqual(comparisons, 4)

        # Binary search by ID
        res_id = binary_search_by_id(self.sample_plants, 3)
        self.assertIsNotNone(res_id["found"])
        self.assertEqual(res_id["found"]["common_name"], "Sweet Basil")

        # Binary search by Name
        res_name = binary_search_by_name(self.sample_plants, "Peace Lily")
        self.assertIsNotNone(res_name["found"])
        self.assertEqual(res_name["found"]["plant_id"], 2)

    def test_engine_integration(self) -> None:
        engine = GreenhouseDSAEngine(seed_defaults=True)
        task = engine.dequeue_watering(actor="Tester")
        self.assertIsNotNone(task)
        self.assertEqual(engine.activity_stack.peek()["action"], "WATER_PLANT")


if __name__ == "__main__":
    unittest.main(verbosity=2)
