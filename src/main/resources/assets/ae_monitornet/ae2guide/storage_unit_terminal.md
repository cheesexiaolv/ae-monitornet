---
navigation:
  parent: index.md
  title: ME Storage Unit Terminal
  icon: ae_monitornet:storage_unit_terminal
  position: 10
item_ids:
  - ae_monitornet:storage_unit_terminal
  - ae_monitornet:wireless_storage_unit_terminal
---

# ME Storage Unit Terminal

<ItemImage id="ae_monitornet:storage_unit_terminal" scale="2" />
<ItemImage id="ae_monitornet:wireless_storage_unit_terminal" scale="2" />

The **ME Storage Unit Terminal** (and its wireless variant) groups network storage by **storage unit** — such as ME Drives and ME Storage Buses — instead of flattening everything into a single grid.

## Browsing & Targeted Insertion

* Each storage unit is displayed as a collapsible section showing at least one row (even when empty).
* **Only expanded units** accept inserted items:
  * If exactly **one** unit is expanded, inserting anywhere in the terminal targets that unit.
  * If **multiple** units are expanded, move the cursor over the desired unit's section before inserting. If that unit is full, the item will not spill over into other units.
* Left toolbar controls include **Expand/Collapse All**, **Key Type Filter** (via AE2's native selector), and **Storage Unit Sorting**:
  * Priority (High → Low / Low → High)
  * Name (A → Z)
  * Stored Types (Most first)
  * Cell Occupancy (Highest first)

## Highlighting & Remote Configuration

* **Locate** highlights the storage unit block in the world.
* **Configure** (left of Locate):
  * Left-click to remotely open supported storage unit UIs (when the chunk is loaded on the client), with a **Return** button to jump straight back to the terminal.
  * Shift+left-click to adjust the unit's storage priority directly.

## Recipes

<RecipeFor id="ae_monitornet:storage_unit_terminal" />
<RecipeFor id="ae_monitornet:wireless_storage_unit_terminal" />
