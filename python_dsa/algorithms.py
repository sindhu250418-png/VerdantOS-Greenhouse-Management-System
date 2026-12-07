"""
algorithms.py
-------------
Subject: Data Structures Using Python
Implements Searching and Sorting algorithms from scratch for plant records:
  - Searching: Linear Search O(n), Binary Search by ID O(log n), Binary Search by Name O(log n)
  - Sorting:   Merge Sort O(n log n), Quick Sort O(n log n) average
"""

from typing import Any, Dict, List, Tuple


def _extract_sort_value(plant: Dict[str, Any], key: str) -> Any:
    """Normalize field values so strings and numbers compare consistently."""
    value = plant.get(key)
    if value is None:
        return "" if key in ("common_name", "scientific_name", "category", "growth_stage", "next_watering_date") else 0
    if isinstance(value, str):
        return value.lower()
    return value


def linear_search_plants(
    plants: List[Dict[str, Any]],
    query: str,
    field: str = "all",
) -> Tuple[List[Dict[str, Any]], int]:
    """
    Linear Search (Sequential Scan) - Time Complexity: O(n).

    Scans every plant record sequentially and returns all records where `query`
    matches the specified field (or any searchable text field when field == 'all'),
    along with the number of comparisons performed.
    """
    q = str(query).strip().lower()
    if not q:
        return list(plants), 0

    matches: List[Dict[str, Any]] = []
    comparisons = 0
    searchable_fields = ("common_name", "scientific_name", "category", "growth_stage", "notes")

    for plant in plants:
        comparisons += 1
        if field == "all":
            if any(q in str(plant.get(f, "")).lower() for f in searchable_fields) or q == str(plant.get("plant_id", "")):
                matches.append(plant)
        elif field == "plant_id":
            if str(plant.get("plant_id", "")) == q:
                matches.append(plant)
        else:
            if q in str(plant.get(field, "")).lower():
                matches.append(plant)

    return matches, comparisons


def binary_search_by_id(
    plants: List[Dict[str, Any]],
    target_id: int,
) -> Dict[str, Any]:
    """
    Binary Search by Plant ID - Time Complexity: O(log n) on sorted input.

    Sorts a working copy by `plant_id` via Merge Sort if needed, then performs
    iterative binary search. Returns the matched record, its sorted index,
    and comparison count for algorithmic analysis.
    """
    sorted_plants = merge_sort_plants(plants, key="plant_id", reverse=False)
    low = 0
    high = len(sorted_plants) - 1
    comparisons = 0
    target = int(target_id)

    while low <= high:
        mid = (low + high) // 2
        comparisons += 1
        mid_id = int(sorted_plants[mid].get("plant_id", 0))

        if mid_id == target:
            return {
                "found": sorted_plants[mid],
                "index": mid,
                "comparisons": comparisons,
                "algorithm": "Binary Search (O(log n))",
            }
        elif mid_id < target:
            low = mid + 1
        else:
            high = mid - 1

    return {
        "found": None,
        "index": -1,
        "comparisons": comparisons,
        "algorithm": "Binary Search (O(log n))",
    }


def binary_search_by_name(
    plants: List[Dict[str, Any]],
    target_name: str,
) -> Dict[str, Any]:
    """
    Binary Search by Exact Common Name - Time Complexity: O(log n).

    Sorts records alphabetically using Quick Sort, then locates the exact
    plant common_name (case-insensitive) via binary search.
    """
    sorted_plants = quick_sort_plants(plants, key="common_name", reverse=False)
    low = 0
    high = len(sorted_plants) - 1
    comparisons = 0
    target = str(target_name).strip().lower()

    while low <= high:
        mid = (low + high) // 2
        comparisons += 1
        mid_name = str(sorted_plants[mid].get("common_name", "")).strip().lower()

        if mid_name == target:
            return {
                "found": sorted_plants[mid],
                "index": mid,
                "comparisons": comparisons,
                "algorithm": "Binary Search by Name (O(log n))",
            }
        elif mid_name < target:
            low = mid + 1
        else:
            high = mid - 1

    return {
        "found": None,
        "index": -1,
        "comparisons": comparisons,
        "algorithm": "Binary Search by Name (O(log n))",
    }


def merge_sort_plants(
    plants: List[Dict[str, Any]],
    key: str = "health_score",
    reverse: bool = False,
) -> List[Dict[str, Any]]:
    """
    Merge Sort (Divide & Conquer) - Time Complexity: O(n log n) worst/avg/best.
    Space Complexity: O(n). Stable sorting algorithm.
    """
    if len(plants) <= 1:
        return list(plants)

    mid = len(plants) // 2
    left_half = merge_sort_plants(plants[:mid], key=key, reverse=reverse)
    right_half = merge_sort_plants(plants[mid:], key=key, reverse=reverse)
    return _merge(left_half, right_half, key=key, reverse=reverse)


def _merge(
    left: List[Dict[str, Any]],
    right: List[Dict[str, Any]],
    key: str,
    reverse: bool,
) -> List[Dict[str, Any]]:
    merged: List[Dict[str, Any]] = []
    i = 0
    j = 0

    while i < len(left) and j < len(right):
        left_val = _extract_sort_value(left[i], key)
        right_val = _extract_sort_value(right[j], key)

        take_left = (left_val >= right_val) if reverse else (left_val <= right_val)
        if take_left:
            merged.append(left[i])
            i += 1
        else:
            merged.append(right[j])
            j += 1

    merged.extend(left[i:])
    merged.extend(right[j:])
    return merged


def quick_sort_plants(
    plants: List[Dict[str, Any]],
    key: str = "common_name",
    reverse: bool = False,
) -> List[Dict[str, Any]]:
    """
    Quick Sort (Divide & Conquer) - Average Time Complexity: O(n log n).
    Uses middle-element pivot partitioning to avoid worst-case on pre-sorted data.
    """
    if len(plants) <= 1:
        return list(plants)

    pivot_item = plants[len(plants) // 2]
    pivot_val = _extract_sort_value(pivot_item, key)

    less: List[Dict[str, Any]] = []
    equal: List[Dict[str, Any]] = []
    greater: List[Dict[str, Any]] = []

    for item in plants:
        val = _extract_sort_value(item, key)
        if val < pivot_val:
            less.append(item)
        elif val > pivot_val:
            greater.append(item)
        else:
            equal.append(item)

    if reverse:
        return quick_sort_plants(greater, key=key, reverse=True) + equal + quick_sort_plants(less, key=key, reverse=True)
    return quick_sort_plants(less, key=key, reverse=False) + equal + quick_sort_plants(greater, key=key, reverse=False)
