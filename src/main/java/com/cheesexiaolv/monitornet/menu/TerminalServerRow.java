package com.cheesexiaolv.monitornet.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.Parts.AdvancedThroughputMonitorPart;
import com.cheesexiaolv.monitornet.Parts.IMonitorRef;
import com.cheesexiaolv.monitornet.Parts.ITerminalSettingsHost;
import com.cheesexiaolv.monitornet.Parts.MonitorRefs;
import com.cheesexiaolv.monitornet.network.TerminalRow;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;

/**
 * 服务端聚合行（可能由多个监控器供给），由 {@link ThroughputTerminalMenu} 使用。
 *
 * <p>持的是 {@link IMonitorRef} 而不是具体的零件类型 —— 这样本模组自家的监控器与
 * AAE 的监控器能混在同一张表里（同 key 合并、按坐标排序、选最细档位当数值来源）。
 */
final class TerminalServerRow {

    /** 行排序：按预计算的显示名（忽略大小写）→ 注册 ID；最终由菜单追加按行 ID 兜底。 */
    static final Comparator<TerminalServerRow> ROW_ORDER = Comparator
            .comparing((TerminalServerRow row) -> row.sortName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(row -> row.sortId);

    /** 来源排序：维度 → x → y → z → 档位 → 是否高级（AE2 的 Set 顺序不保证，排一下才稳定）。 */
    private static final Comparator<IMonitorRef> MONITOR_ORDER = Comparator
            .comparing((IMonitorRef monitor) -> {
                var dimension = monitor.dimension();
                return dimension == null ? "" : dimension.toString();
            })
            .thenComparingInt(monitor -> monitor.pos().getX())
            .thenComparingInt(monitor -> monitor.pos().getY())
            .thenComparingInt(monitor -> monitor.pos().getZ())
            .thenComparingInt(IMonitorRef::routineOrdinal)
            .thenComparing(IMonitorRef::advanced);

    final AEKey key;
    final String sortName;
    final String sortId;
    final List<IMonitorRef> monitors = new ArrayList<>();
    /** 有历史曲线的高级监控器（本模组专属；AAE 的部件没有历史，这里恒为 null）。 */
    @Nullable
    AdvancedThroughputMonitorPart historySource;
    long amount;
    double ratePerTick;

    TerminalServerRow(AEKey key) {
        this.key = key;
        this.sortName = key.getDisplayName().getString();
        this.sortId = key.getId().toString();
    }

    /**
     * 收集本网络上的所有吞吐量监控器：
     * 本模组自己的（普通 + 高级）以及装了 AdvancedAE 时它的监控器。
     *
     * <p>必须遍历 {@code grid.getMachineClasses()} 再按可赋值性筛选：AE2 按运行时类登记机器，
     * 直接查基类会漏掉子类与 AAE 的独立类。
     */
    static void collectMonitors(IGrid grid, Map<AEKey, TerminalServerRow> byKey) {
        for (var machineClass : grid.getMachineClasses()) {
            if (!MonitorRefs.isMonitorClass(machineClass)) {
                continue;
            }
            collectFromClass(grid, machineClass, byKey);
        }
    }

    private static void collectFromClass(IGrid grid, Class<?> monitorClass, Map<AEKey, TerminalServerRow> byKey) {
        for (var monitor : grid.getActiveMachines(monitorClass)) {
            IMonitorRef ref = MonitorRefs.of(monitor);
            if (ref == null) {
                continue;
            }
            AEKey key = ref.displayed();
            if (key == null) {
                continue;
            }
            byKey.computeIfAbsent(key, TerminalServerRow::new).addMonitor(ref);
        }
    }

    void addMonitor(IMonitorRef monitor) {
        this.monitors.add(monitor);
        if (this.historySource == null && monitor.historySource() instanceof AdvancedThroughputMonitorPart advanced) {
            this.historySource = advanced;
        }
    }

    /**
     * 数值来源：优先有历史的高级监控器（它按全局采样间隔走），否则取档位最细的那个；
     * 档位相同就按坐标取第一个。同一网络里同 key 的数据本来就是同一份，取谁都不会改变结果。
     */
    void computeValues() {
        this.monitors.sort(MONITOR_ORDER);

        IMonitorRef source = null;
        if (this.historySource != null) {
            for (var monitor : this.monitors) {
                if (monitor.historySource() == this.historySource) {
                    source = monitor;
                    break;
                }
            }
        }
        if (source == null) {
            source = this.monitors.get(0);
            for (var monitor : this.monitors) {
                if (monitor.routineOrdinal() < source.routineOrdinal()) {
                    source = monitor;
                }
            }
        }
        this.amount = source.amount();
        this.ratePerTick = source.lastReportedValue() / Math.max(1, source.routineTicks());
    }

    TerminalRow toTerminalRow(ITerminalSettingsHost settings, int id, long amount, double rate) {
        var setting = settings.getSetting(this.key);
        var sources = new ArrayList<TerminalRow.Source>(this.monitors.size());
        for (var monitor : this.monitors) {
            var dimension = monitor.dimension();
            sources.add(new TerminalRow.Source(
                    monitor.pos(),
                    dimension == null ? "" : dimension.toString(),
                    monitor.routineOrdinal(),
                    monitor.advanced()));
        }
        return new TerminalRow(id, this.key, amount, rate, this.historySource != null,
                setting.largeUnit(), setting.routineOrdinal(),
                setting.window().ordinal(), setting.metric().ordinal(), List.copyOf(sources));
    }

    /** 零分配检查当前监控器来源列表是否与上次全量包里的 {@code sources} 完全一致。 */
    boolean sourcesMatch(List<TerminalRow.Source> previous) {
        if (previous.size() != this.monitors.size()) {
            return false;
        }
        for (int i = 0; i < this.monitors.size(); i++) {
            var monitor = this.monitors.get(i);
            var prev = previous.get(i);
            if (!prev.pos().equals(monitor.pos())
                    || prev.routineOrdinal() != monitor.routineOrdinal()
                    || prev.advanced() != monitor.advanced()
                    || !dimensionMatches(prev.dimension(), monitor.dimension())) {
                return false;
            }
        }
        return true;
    }

    private static boolean dimensionMatches(String expected, @Nullable net.minecraft.resources.ResourceLocation actual) {
        if (actual == null) {
            return expected.isEmpty();
        }
        String ns = actual.getNamespace();
        String path = actual.getPath();
        return expected.length() == ns.length() + 1 + path.length()
                && expected.charAt(ns.length()) == ':'
                && expected.startsWith(ns)
                && expected.endsWith(path);
    }
}
