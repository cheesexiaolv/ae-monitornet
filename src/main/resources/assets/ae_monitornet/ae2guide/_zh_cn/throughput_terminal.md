---
navigation:
  parent: index.md
  title: ME存储监控终端
  icon: ae_monitornet:throughput_terminal
  position: 20
item_ids:
  - ae_monitornet:throughput_terminal
  - ae_monitornet:wireless_throughput_terminal
---

# ME存储监控终端

<Row gap="16">
  <ItemImage id="ae_monitornet:throughput_terminal" scale="3" />
  <ItemImage id="ae_monitornet:wireless_throughput_terminal" scale="3" />
</Row>

**ME存储监控终端**需要供电与频道，它会自动汇总同一 ME 网络中的全部 [ME吞吐量监控器](throughput_monitor.md)。监控同一物品或流体的多个监控器会被合并为同一行，显示图标、存量与合计速率。

## 列表与浮动曲线窗口

* 左侧工具栏可一键切换**全局速率档位**（`t / s / m`），作用于全部行；同时支持调整终端高度与滚轮滚动。
* **双击某一行**可打开或关闭该行的浮动曲线子窗口（按住标题栏可拖动）。子窗口内支持切换时间窗（`10s / 1m / 10m / 60m`）、指标（**储量 / 流速 / 加速度**）、流体单位（**mB / B**），以及点击**定位**在世界中高亮对应监控器。
* 绘制历史曲线要求该行至少包含一台 [高级ME吞吐量监控器](throughput_monitor.md)。

## <ItemLink id="ae_monitornet:wireless_throughput_terminal" />

与有线版本功能一致，作为 AE2 无线终端绑定使用，可在无线访问点覆盖范围内远程查看网络监控状态；安装 AE2WTLib 时也可并入通用终端。

## 合成配方

<Row gap="16">
  <RecipeFor id="ae_monitornet:throughput_terminal" />
  <RecipeFor id="ae_monitornet:wireless_throughput_terminal" />
</Row>
