---
navigation:
  parent: index.md
  title: ME存储单元终端
  icon: ae_monitornet:storage_unit_terminal
  position: 10
item_ids:
  - ae_monitornet:storage_unit_terminal
  - ae_monitornet:wireless_storage_unit_terminal
---

# ME存储单元终端

<ItemImage id="ae_monitornet:storage_unit_terminal" scale="2" />
<ItemImage id="ae_monitornet:wireless_storage_unit_terminal" scale="2" />

**ME存储单元终端**（及其无线版本）按**存储单元**（如 ME 驱动器、ME 存储总线等）分组展示网络中的物品与流体，便于按单元浏览、存取与配置。

## 分组浏览与定向存入

* 每个存储单元都是一个可折叠分区；即使为空也会保留一行显示。
* **只有展开的存储单元**允许存入物品：
  * 仅展开**一个**单元时，在终端任意位置均可存入该单元；
  * 同时展开**多个**单元时，需将光标移至目标单元区域内再存入；若该单元已满，不会自动溢出到其他单元。
* 左侧工具栏支持**全部展开/折叠**、**可见类型筛选**（复用 AE2 原生选择器）以及**存储单元排序**：
  * 优先级（高→低 / 低→高）
  * 名称（A→Z）
  * 存储种类（多→少）
  * 槽位占用率（高→低）

## 高亮定位与远程配置

* **定位**按钮可在世界中高亮对应存储单元的位置。
* **配置**按钮（位于定位左侧）：
  * 左键远程打开支持的存储单元界面（需客户端已加载目标区块），并带有**返回 ME存储单元终端**按钮；
  * Shift+左键可直接配置该存储单元的优先级。

## 合成配方

<RecipeFor id="ae_monitornet:storage_unit_terminal" />
<RecipeFor id="ae_monitornet:wireless_storage_unit_terminal" />
