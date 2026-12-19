---
navigation:
  parent: index.md
  title: ME存储单元终端
  icon: ae_monitornet:storage_unit_terminal
  position: 30
item_ids:
  - ae_monitornet:storage_unit_terminal
  - ae_monitornet:wireless_storage_unit_terminal
---

# ME存储单元终端

<Row gap="16">
  <ItemImage id="ae_monitornet:storage_unit_terminal" scale="3" />
  <ItemImage id="ae_monitornet:wireless_storage_unit_terminal" scale="3" />
</Row>

**ME存储单元终端**按物理**存储单元**（如 ME 驱动器、ME 存储总线等）分组展示网络库存，方便按单元单独存取、排查与配置。

## 折叠与定向存入

* 每个存储单元都是独立的可折叠分区；单元为空时也会保留一行空白槽位。
* **仅展开的存储单元**允许存入物品：
  * 仅展开**一个**单元时，在终端任意位置存入都会进入该单元；
  * 同时展开**多个**单元时，需将光标移至目标单元区域内再存入；若该单元已满，不会自动转存至其他单元。

## 排序与筛选

* 左侧工具栏支持**全部展开/折叠**、筛选**可见类型**，以及切换**存储单元排序**：
  * 优先级（高→低 / 低→高）
  * 名称（A→Z）
  * 存储种类（多→少）
  * 槽位占用率（高→低）

## 定位与远程配置

* **定位**按钮可在世界中高亮对应存储单元的位置。
* **配置**按钮（位于定位左侧）：
  * **左键**远程打开支持的存储单元界面（需客户端已加载目标区块），并带有**返回**按钮可一键回到本终端；
  * **Shift+左键**可直接调整该存储单元的优先级。

## <ItemLink id="ae_monitornet:wireless_storage_unit_terminal" />

与有线版本功能一致，可作为 AE2 无线终端绑定使用，安装 AE2WTLib 时也可并入通用终端。

## 合成配方

<Row gap="16">
  <RecipeFor id="ae_monitornet:storage_unit_terminal" />
  <RecipeFor id="ae_monitornet:wireless_storage_unit_terminal" />
</Row>
