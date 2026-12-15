package com.cheesexiaolv.monitornet.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.cheesexiaolv.monitornet.Logic.KeyUnits;
import com.cheesexiaolv.monitornet.Logic.TerminalSettings;
import com.cheesexiaolv.monitornet.Logic.ThroughputHistory;
import com.cheesexiaolv.monitornet.network.TerminalRow;

import net.minecraft.network.chat.Component;

/**
 * 存储监控终端列表与浮动子窗口共用的行文本格式化工具（纯展示，不持有状态）。
 */
final class TerminalRowFormat {

    private TerminalRowFormat() {
    }

    /** 该行的显示单位后缀（流体 mB/B，物品为空）。 */
    static String unitOf(TerminalRow row) {
        return KeyUnits.valueUnit(row.key(), row.largeUnit());
    }

    /** 图表纵轴的单位（存量 = 单位符号；流速 = 单位/档位；加速度 = 单位/档位/秒）。 */
    static String unitText(TerminalRow row, ThroughputHistory.Metric metric) {
        return KeyUnits.chartUnit(row.key(), row.largeUnit(), row.routineOrdinal(), metric);
    }

    static String amountText(TerminalRow row) {
        double value = KeyUnits.displayValue(row.key(), row.amount(), row.largeUnit());
        return ChartMath.formatCompact(value) + unitOf(row);
    }

    /** 列表里的速率：紧凑数值 + "/t|s|m"，不带单位符号（单位在存量列和悬停提示里）。 */
    static String rowRateText(TerminalRow row) {
        double value = KeyUnits.displayValue(row.key(),
                row.ratePerTick() * TerminalSettings.routineTicks(row.routineOrdinal()), row.largeUnit());
        return signedCompact(value) + "/" + TerminalSettings.routineUnit(row.routineOrdinal());
    }

    /** 悬停提示里的完整速率（带单位符号）。 */
    static String rateText(TerminalRow row) {
        double value = KeyUnits.displayValue(row.key(),
                row.ratePerTick() * TerminalSettings.routineTicks(row.routineOrdinal()), row.largeUnit());
        return signedCompact(value) + unitOf(row) + "/" + TerminalSettings.routineUnit(row.routineOrdinal());
    }

    private static String signedCompact(double value) {
        double abs = Math.abs(value);
        String text = abs >= 10 ? ChartMath.format((float) abs) : String.format(Locale.ENGLISH, "%.2f", abs);
        String sign = value > 0 ? "+" : value < 0 ? "-" : "";
        return sign + text;
    }

    /** 行的悬停提示：名称 / 存量 / 速率 / 各来源监控器。 */
    static List<Component> buildRowTooltip(TerminalRow row) {
        var lines = new ArrayList<Component>();
        lines.add(row.key().getDisplayName());
        lines.add(Component.translatable("gui.ae_monitornet.terminal.tip.amount", amountText(row)));
        lines.add(Component.translatable("gui.ae_monitornet.terminal.tip.rate", rateText(row)));
        for (var source : row.sources()) {
            String prefix = source.advanced() ? "★ " : "· ";
            lines.add(Component.literal(prefix + shortDimension(source.dimension()) + " "
                    + source.pos().toShortString()));
        }
        if (!row.hasHistory()) {
            lines.add(Component.translatable("gui.ae_monitornet.terminal.tip.no_history"));
        }
        return lines;
    }

    private static String shortDimension(String dimension) {
        int idx = dimension.indexOf(':');
        return idx < 0 ? dimension : dimension.substring(idx + 1);
    }
}
