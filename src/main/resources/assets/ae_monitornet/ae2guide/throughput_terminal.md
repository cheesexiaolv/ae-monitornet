---
navigation:
  parent: index.md
  title: ME Storage Monitor Terminal
  icon: ae_monitornet:throughput_terminal
  position: 20
item_ids:
  - ae_monitornet:throughput_terminal
  - ae_monitornet:wireless_throughput_terminal
---

# ME Storage Monitor Terminal

<Row gap="16">
  <ItemImage id="ae_monitornet:throughput_terminal" scale="3" />
  <ItemImage id="ae_monitornet:wireless_throughput_terminal" scale="3" />
</Row>

The **ME Storage Monitor Terminal** is a powered, channel-consuming terminal that lists every [ME Throughput Monitor](throughput_monitor.md) on the same ME network. Monitors watching the same item or fluid are automatically merged into a single row showing icon, stored amount, and combined rate.

## Terminal Controls & Floating Charts

* Switch the global rate tier (`t / s / m`) from the sidebar to apply across all rows.
* Resize the terminal height from the left toolbar and scroll with the mouse wheel.
* **Double-click a row** to open or close its draggable chart window. Inside the window you can switch time window (`10s / 1m / 10m / 60m`), metric (**Storage / Flow / Acceleration**), fluid unit (**mB / B**), or click **Locate** to highlight the monitor in the world.
* Historical curves require at least one [Advanced ME Throughput Monitor](throughput_monitor.md) watching that row's key.

## <ItemLink id="ae_monitornet:wireless_throughput_terminal" />

Works identically to the wired terminal as an AE2 wireless terminal. Link it via a Wireless Access Point to monitor your network remotely. When AE2WTLib is installed, it can also be integrated into the Universal Terminal.

## Recipes

<Row gap="16">
  <RecipeFor id="ae_monitornet:throughput_terminal" />
  <RecipeFor id="ae_monitornet:wireless_throughput_terminal" />
</Row>
