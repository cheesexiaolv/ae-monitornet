---
navigation:
  parent: index.md
  title: ME Throughput Monitors
  icon: ae_monitornet:advanced_throughput_monitor
  position: 10
item_ids:
  - ae_monitornet:throughput_monitor
  - ae_monitornet:advanced_throughput_monitor
  - ae_monitornet:throughput_monitor_configurator
---

# ME Throughput Monitors

<Row gap="16">
  <ItemImage id="ae_monitornet:throughput_monitor" scale="3" />
  <ItemImage id="ae_monitornet:advanced_throughput_monitor" scale="3" />
  <ItemImage id="ae_monitornet:throughput_monitor_configurator" scale="3" />
</Row>

Throughput monitors are cable subparts that watch a single item or fluid on an ME network and draw its icon, stored amount, and transfer rate directly on their face. Place multiple monitors across your network and view them together in the [ME Storage Monitor Terminal](throughput_terminal.md).

## <ItemLink id="ae_monitornet:throughput_monitor" />

Mount on any ME cable and right-click with an item or fluid container to set the watched key. Right-click with an empty hand to open its interface.

* Supported rate tiers: **per tick / per second / per minute / per 10 minutes**.
* Clearing the watched key stops sampling immediately.

## <ItemLink id="ae_monitornet:advanced_throughput_monitor" />

Adds a configuration slot, local sampling history, and an interactive line chart on top of the basic monitor.

* Select the watched item or fluid inside the configuration slot (fluids can be displayed in **mB** or **B**).
* Chart metrics: **Storage**, **Flow**, and **Acceleration** across selectable time windows (**10s / 1m / 10m / 60m**).
* Only advanced monitors store history; a row in the [ME Storage Monitor Terminal](throughput_terminal.md) can draw a curve only when at least one advanced monitor contributes to it.

## <ItemLink id="ae_monitornet:throughput_monitor_configurator" />

A handheld wrench-style tool. Right-click any throughput monitor to cycle its rate tier (`t / s / m`) without opening its interface.

## Recipes

<Row gap="16">
  <RecipeFor id="ae_monitornet:throughput_monitor" />
  <RecipeFor id="ae_monitornet:advanced_throughput_monitor" />
  <RecipeFor id="ae_monitornet:throughput_monitor_configurator" />
</Row>
