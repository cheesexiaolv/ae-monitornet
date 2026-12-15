# 终端内「按存储元件浏览」——构思记录

- 日期：2026-12-15 ｜ 状态：**方案阶段，未实现** ｜ 目标线：1.21.1（NeoForge 21.1 / AE2 19.2.17）
- 一句话：给原版 ME 终端（以及我们自己的终端）加一个**开关**，把条目列表改成「按存储元件分组」浏览——
  a 物品只出现在 a 元件那一组里。

## 1. 为什么可行（先看结论）

- 需求得到了官方公开 API 的直接支持，**服务端一行 Mixin 都不用**：AE2 的驱动器 / ME 箱子共用
  `IChestOrDrive`，能逐槽拿到「这一个存储单元的存储视图」，再逐个读内容。
- 但**不能**靠「把终端 host 的存储实例换成当前选中的元件」来做到 1.21.1：
  19.2.17 的 `MEStorageMenu` 已经**删掉**了 15.x 那句「host 存储实例变了就关菜单」的检查
  （`appeng/menu/me/common/MEStorageMenu.java:126` 现在只剩 `Objects.requireNonNull(host.getInventory())`），
  切单元后界面会**静默显示旧数据**，比崩还难查。

## 2. API 证据（1.20.1 / 15.4.10 与 1.21.1 / 19.2.17 两边核对过）

| 能力 | 入口 | 备注 |
|---|---|---|
| 驱动器逐槽 | `IChestOrDrive.getCellCount()` / `getCellInventory(int) : MEStorage` / `getOriginalCellInventory(int) : StorageCell` | 签名两版一致；驱动器 10 槽、ME 箱子 1 槽 |
| 找驱动器 | `IGrid#getMachineClasses()` + `getActiveMachines(Class)`，用 `isAssignableFrom` 遍历 | 直接按接口取会漏派生类 |
| 读内容 | `MEStorage#getAvailableStacks(KeyCounter)` | O(类型数)，命中元件内部缓存后不读 NBT |
| 存储总线 | `StorageBusPart#getInternalHandler()`（19.2.17 在 `:253`） | 一条总线 = 一个外部容器，不是一个槽 |
| 兜底 | `IStorageProvider#mountInventories(IStorageMounts)` | 能拿到 `owner / storage / priority`，覆盖第三方存储机器 |
| 筛选 | `MEStorageScreen#createPartitionList(List<ItemStack>)`（`MEStorageScreen.java:174`）| 原版视图元件过滤就走它，可复用 |

**不可达**：`NetworkStorage.getAvailableStacks` 把所有挂载累加进同一个 `KeyCounter`
（`appeng/me/storage/NetworkStorage.java:204-219`）；本就没有「这个 key 来自哪个单元」的归属信息，
必须在驱动器 / 元件这一层扫。

**没有变更事件**：两版 AE2 都没有「单元内容变了」的事件 ⇒ 刷新只能：每 tick 比 O(1) 的
`getCellItem` / `getCellStatus`，变了才重扫该槽；数量级变化靠 1～2 s 低频重扫当前可见槽。

详细核实见 `D:\MC_mod\reference\ae2-percell-api.md`（597 行，两版本逐条对照）。

## 3. 学到的：ae2Supergiant 的 `CellTerminal`

参考对象是 1.12.2 Cleanroom 的 **AppliedEnergistics2-Supergiant**（作者 Circulate233），
它把 AE2 1.21.1 搬到 1.12.2 并做了一个 `ae2/api/cellterminal` 子系统（参考 Aedial/DiskTerminal）。
完整分析见 `D:\MC_mod\reference\ae2supergiant-cellterminal.md`（486 行，111 处 `文件:行号`）。

值得抄的四条：

1. **目标可插拔**：驱动器 / ME 箱子 / 存储总线 / 子网 / 临时元件都实现同一个 `CellTerminalTarget`，
   按 `kindId → resolver` 注册，`locator` 反查活对象 + `requireStableTarget` 双校验。
2. **服务端快照 + 内容指纹**（`contentRevision`）当乐观锁；客户端从不直接读存储。
3. **预览 → 计划签名 → 一次性 token → 执行前复验**（不可原子操作的唯一安全做法）。
4. **分块同步 + 三档限流**（按单元 / 翻页 / 显示上限）+ 虚拟化行列表。

它 bug 多的根因（别学）：每 5 s 无条件全量重扫且同一单元内容**算两遍**；同步不是增量，
编码超 8 MiB 直接降级成「离线」还不报错；写路径没有乐观锁、回滚顺序反了会静默丢物品；
扫描过程写 NBT；`simulateWithPartition` 是真的改分区再改回来。

## 4. 两种形态 + 开关

![方案 A · 分组](mockups/concept-1-grouped.png)

![方案 B · 侧栏](mockups/concept-2-sidebar.png)

![开关三态](mockups/concept-3-toggle.png)

| | 方案 A · 分组（组头占行） | 方案 B · 单元侧栏（过滤） |
|---|---|---|
| 效果 | 每个单元一组：组头一行 + 组内物品格，可折叠 | 原版网格不动，左边缘多一列单元标签，点选即过滤 |
| 表达力 | 「a 物品只出现在 a 元件区域」——最贴合需求 | 只能「只看某个元件」，看不到分界 |
| 改动面 | 要接管 `MEStorageScreen.init()` 的槽位生成与滚动行数 | 只加一个 widget + 往 `Repo` 的 partition list 追加一条条件 |
| 原版体验 | 排序 / 搜索 / 取物沿用，但行数会被组头占用 | 100% 原样 |
| 风险 | 中 | 低 |

开关：面板左边缘外侧 5 号按钮（与 AE2 自己的左侧工具栏同一套挂法），左键开关、右键在两种形态间切；
状态按终端实例记在客户端配置，**不写进物品 NBT**。

## 5. 实现挂点（1.21.1 / 19.2.17）

- 物品格是**真实槽位**不是自绘列表：`MEStorageScreen.init()` 先 `slots.removeIf(RepoSlot)`，
  再按 `rows × slotsPerRow` 用 `style.getSlotPos(row, col)` 重新塞 `RepoSlot`
  （`appeng/client/gui/me/common/MEStorageScreen.java:270-291`）；滚动行数在同一套计算里
  （`updateScrollbar()`，`:250-258`）。⇒ 方案 A 的组头必须吃掉整整一行（18px）。
- 几何全在样式表：`getSlotPos = (7+18c, 18+18r)`、`getScreenHeight(rows) = 152+(rows-2)*18`
  （`appeng/client/gui/style/TerminalStyle.java:84-101`）。
- 客户端条目来自 `Repo`（`appeng/client/gui/me/common/Repo.java`），已有搜索串与
  `setPartitionList(IPartitionList)`（`MEStorageScreen.java:616`），方案 B 复用这条路径。
- 客户端需要的最小 hook：`@Inject`（插按钮 / 侧栏 widget；方案 A 还要接管槽位生成）

  `@Accessor`（读 `repo`、`rows`）——**不引入 `@Redirect`**（仓库既有约定）。

## 6. 风险与注意事项

- 19.x `MEStorageMenu` 少了实例一致性检查 ⇒ 绝不用「换存储实例」切换单元（见 §1）。
- 服务端扫描要**纯读**、不落盘、不加载区块（写路径先 `isLoaded(pos)`）。
- 逐单元枚举在大网络（50+ 单元 × 数百类型）有成本 ⇒ 快照 + 内容指纹缓存，只在变化时重算。
- 分组视图里组头的「占用条」用字节占用率（过半变橙、快满变红），别用类型数当进度。
- 单元很多时折叠态要记住（客户端侧），否则每次开窗都全展开。

## 7. 待定（下次开工前先拍板）

1. 先做 B 还是直接上 A？（倾向先 B：1 个 widget + 1 条过滤，先把数据链跑通）
2. 首版组头覆盖哪些：只驱动器 + ME 箱子（同一个 `IChestOrDrive`），还是连存储总线 / 便携元件 / 子网？
3. 首版是否只读：分区 / 优先级写入要不要后置？

## 8. 参考产物

- 概念图与说明：`docs/mockups/`（图由 `D:\MC_mod\tools\make_term_mock.py` 生成，几何取自上面两份源码与
  `assets/ae2/textures/guis/terminal.png` 分片，改尺寸重跑即可；贴图从 `libs/appliedenergistics2-19.2.17.jar` 里取）
- 调研文档：`D:\MC_mod\reference\ae2supergiant-cellterminal.md`、`D:\MC_mod\reference\ae2-percell-api.md`
- Supergiant 反编译中间产物：`D:\MC_mod\.tmp\supergiant-cellterminal\`（可删，重建方式：从 jar 抽出
  `ae2/api/cellterminal/**` 等条目，`vineflower-1.10.1.jar -dgs=1 -e=<jar> <classes> <out>`）
