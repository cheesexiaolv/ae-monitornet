---
navigation:
  parent: index.md
  title: ME吞吐量监控器
  icon: ae_monitornet:advanced_throughput_monitor
  position: 10
item_ids:
  - ae_monitornet:throughput_monitor
  - ae_monitornet:advanced_throughput_monitor
  - ae_monitornet:throughput_monitor_configurator
---

# ME吞吐量监控器

<Row gap="16">
  <ItemImage id="ae_monitornet:throughput_monitor" scale="3" />
  <ItemImage id="ae_monitornet:advanced_throughput_monitor" scale="3" />
  <ItemImage id="ae_monitornet:throughput_monitor_configurator" scale="3" />
</Row>

吞吐量监控器是安装在 ME 线缆上的监控部件，用来盯住网络中的**一种**物品或流体，并在面板上直接显示图标、当前存量与传输速率。同一网络中的全部监控器可由 [ME存储监控终端](throughput_terminal.md) 汇总查看。

## <ItemLink id="ae_monitornet:throughput_monitor" />

装在任意 ME 线缆上，手持物品或流体容器右键即可设定监控对象；空手右键打开界面。

* 支持的速率档位：**每 tick / 每秒 / 每分钟 / 每 10 分钟**。
* 未设定监控对象时自动停止采样。

## <ItemLink id="ae_monitornet:advanced_throughput_monitor" />

在基础监控器的基础上增加了配置槽、本地采样历史与折线图。

* 打开界面后将物品或流体放入配置槽即可设定监控对象（流体支持在 **mB** 与 **B** 之间切换）。
* 支持查看**储量 / 流速 / 加速度**三种指标，时间窗可选 **10s / 1m / 10m / 60m**。
* 只有高级监控器会保存历史曲线；[ME存储监控终端](throughput_terminal.md) 中某一行只有在包含高级监控器时才能绘制折线图。

## <ItemLink id="ae_monitornet:throughput_monitor_configurator" />

手持工具，右键任意吞吐量监控器即可循环切换速率档位（`t / s / m`），无需打开界面。

## 合成配方

<Row gap="16">
  <RecipeFor id="ae_monitornet:throughput_monitor" />
  <RecipeFor id="ae_monitornet:advanced_throughput_monitor" />
  <RecipeFor id="ae_monitornet:throughput_monitor_configurator" />
</Row>
