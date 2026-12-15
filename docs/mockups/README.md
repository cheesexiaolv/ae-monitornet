# 概念图：原版 ME 终端内「按存储元件浏览」

配套设计记录：[`../cell-browser-terminal.md`](../cell-browser-terminal.md)

| 文件 | 内容 |
|---|---|
| `concept-1-grouped.png` | 方案 A · 分组：每个存储单元一行组头（折叠 / 占用条 / 元件图标）+ 组内物品格 |
| `concept-2-sidebar.png` | 方案 B · 侧栏：原版网格不动，面板左边缘一列单元标签，点选过滤 |
| `concept-3-toggle.png` | 「单元视图」开关的三种状态与切换方式 |

几何全部按 AE2 19.2.17 实测：面板宽 195、槽位 `(7+18c, 18+18r)`、行高 18、
面板高 `152+(rows-2)*18`（`TerminalStyle.java:84-101`），底图用 `terminal.png` 的分片
（`assets/ae2/screens/terminals/base_terminal.json`）。

重新生成（改尺寸 / 改文案后跑）：

```powershell
python D:\MC_mod\tools\make_term_mock.py
# 产物写到 D:\MC_mod\.tmp\ae2-term-mock\out\，再复制到本目录
```

脚本依赖的材料：`assets/ae2/textures/guis/terminal.png` 与若干物品贴图
（从 `libs/appliedenergistics2-19.2.17.jar` 抽出，放在 `.tmp/ae2-term-mock/tex/`）。
