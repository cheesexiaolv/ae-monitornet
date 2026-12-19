---
navigation:
  parent: index.md
  title: ME Storage Unit Terminal
  icon: ae_monitornet:storage_unit_terminal
  position: 30
item_ids:
  - ae_monitornet:storage_unit_terminal
  - ae_monitornet:wireless_storage_unit_terminal
---

# ME Storage Unit Terminal

<Row gap="16">
  <ItemImage id="ae_monitornet:storage_unit_terminal" scale="3" />
  <ItemImage id="ae_monitornet:wireless_storage_unit_terminal" scale="3" />
</Row>

The **ME Storage Unit Terminal** groups ME storage by physical **storage unit** — such as ME Drives and ME Storage Buses — instead of flattening everything into a single grid.

## Folding & Targeted Insertion

* Each storage unit forms a collapsible section and still shows one empty row when it holds no items.
* **Only expanded units** accept inserted items:
  * If exactly **one** unit is expanded, inserting anywhere in the terminal places items into that unit.
  * If **multiple** units are expanded, hover over the target unit's section before inserting. If that unit is full, items will not spill over into other units.

## Sorting & Filtering

* Use the left toolbar to **Expand/Collapse All**, filter **visible key types**, and cycle **Storage Unit Sorting**:
  * Priority (High → Low / Low → High)
  * Name (A → Z)
  * Stored Types (Most first)
  * Cell Occupancy (Highest first)

## Locate & Remote Configuration

* **Locate** highlights the storage unit block in the world.
* **Configure** (to the left of Locate):
  * **Left-click** remotely opens supported storage unit GUIs (when the target chunk is loaded), with a **Return** button to jump right back to this terminal.
  * **Shift+left-click** edits the unit's storage priority directly.

## <ItemLink id="ae_monitornet:wireless_storage_unit_terminal" />

Works identically as an AE2 wireless terminal and integrates with AE2WTLib Universal Terminal when installed.

## Recipes

<Row gap="16">
  <RecipeFor id="ae_monitornet:storage_unit_terminal" />
  <RecipeFor id="ae_monitornet:wireless_storage_unit_terminal" />
</Row>
