---
navigation:
  parent: index.md
  title: Prototype ME Camera
  icon: ae_monitornet:prototype_camera
  position: 20
item_ids:
  - ae_monitornet:prototype_camera
---

# Prototype ME Camera

<ItemImage id="ae_monitornet:prototype_camera" scale="2" />

The **Prototype ME Camera** is a cable subpart that captures a live view in the direction it faces when powered by an ME network. It emits no block light.

## Power & Placement

* Mount it on any side of an ME cable (Smart, Covered, or Glass).
* Consumes **1 AE/t** when enabled and **0 AE/t** when turned off.
* Right-click to open the live camera view and controls.
* The camera emits **0 light** by default.

## Camera Interface

The GUI follows AE2's native interface layout with a 16:9 live viewport:

* **Left toolbar switches** (remain bright in both ON and OFF states):
  * **Power**: turn live capture on or off. When off, the viewport shows a dark screen with subtle scanlines and no text.
  * **Night Vision**: brighten dark areas inside the camera feed.
  * **Panoramic (Clean View)**: hide corner brackets, the REC badge, and bottom coordinate overlay.
* **FOV Slider & Reset**:
  * Drag the recessed slider or scroll the mouse wheel over it to adjust the field of view between **30° and 110°** (±5° per wheel step).
  * Click **Reset** to restore the default **70°** field of view.

## Notes

* Live rendering requires the camera's chunk to be loaded on the client in the same dimension.
* The frame updates on a throttled client-side cadence (~20 FPS) and only runs while the camera GUI is open.

## Recipe

<RecipeFor id="ae_monitornet:prototype_camera" />
