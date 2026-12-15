package com.cheesexiaolv.monitornet.client;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.locks.Lock;

import com.cheesexiaolv.monitornet.Parts.AdvancedThroughputMonitorPart;

import appeng.api.integrations.igtooltip.PartTooltips;
import appeng.api.integrations.igtooltip.TooltipBuilder;
import appeng.api.integrations.igtooltip.TooltipContext;
import appeng.api.integrations.igtooltip.providers.BodyProvider;
import appeng.core.AELog;
import appeng.core.localization.InGameTooltip;
import appeng.parts.reporting.AbstractMonitorPart;

/**
 * 去掉高级吞吐量监控器的"锁定"提示行。
 *
 * <p>AE2 的 {@code StorageMonitorDataProvider} 会<b>无条件</b>输出 {@code Locked}/{@code Unlocked} 一行，
 * 而 {@code PartTooltips} 只有添加没有移除，且所有匹配的 provider 都会执行。
 * 因此这里：
 * <ol>
 *   <li>先触发 {@code TooltipProviders} 类加载，保证 AE2 的静态初始化已注册完毕（避免在标题界面首 tick
 *       时列表为空导致摘除落空、后续进入世界后出现双份提示行）；</li>
 *   <li>持有 {@code PartTooltipProviders.writeLock} 摘除 AE2 原 provider；</li>
 *   <li>仅当摘除成功时才注册我们自己的等价 provider（{@code PartTooltips.addBody} 内部会再次清缓存）。</li>
 * </ol>
 * 反射针对 AE2 19.2 的 {@code PartTooltipProviders}，失败时只记日志、不影响游戏。
 */
public final class MonitorTooltipLockFix implements BodyProvider<AbstractMonitorPart> {

    private static final String AE2_TOOLTIP_PROVIDERS_CLASS =
            "appeng.integration.modules.igtooltip.TooltipProviders";
    private static final String AE2_PART_PROVIDERS_CLASS =
            "appeng.integration.modules.igtooltip.parts.PartTooltipProviders";
    private static final String AE2_PROVIDER_CLASS =
            "appeng.integration.modules.igtooltip.parts.StorageMonitorDataProvider";

    public static void install() {
        try {
            // Ensure AE2's static initializer has registered StorageMonitorDataProvider before we inspect the list.
            Class.forName(AE2_TOOLTIP_PROVIDERS_CLASS);

            var providersClass = Class.forName(AE2_PART_PROVIDERS_CLASS);
            Field field = providersClass.getDeclaredField("bodyProviders");
            field.setAccessible(true);
            List<?> registrations = (List<?>) field.get(null);

            Lock writeLock = resolveWriteLock(providersClass);
            boolean removed;
            if (writeLock != null) {
                writeLock.lock();
            }
            try {
                removed = registrations.removeIf(MonitorTooltipLockFix::isAe2StorageMonitorProvider);
            } finally {
                if (writeLock != null) {
                    writeLock.unlock();
                }
            }

            if (removed) {
                // PartTooltips.addBody acquires writeLock, sorts, and clears PartTooltipProviders.cache.
                PartTooltips.addBody(AbstractMonitorPart.class, new MonitorTooltipLockFix());
            } else {
                AELog.warn("AE MonitorNet: AE2 StorageMonitorDataProvider was not found in PartTooltipProviders; "
                        + "skipping replacement to avoid duplicate monitor tooltips");
            }
        } catch (Throwable t) {
            AELog.warn(t, "AE MonitorNet: failed to strip AE2 monitor lock tooltip line");
        }
    }

    private static boolean isAe2StorageMonitorProvider(Object registration) {
        try {
            var accessor = registration.getClass().getDeclaredMethod("provider");
            accessor.setAccessible(true);
            var provider = accessor.invoke(registration);
            return provider != null && AE2_PROVIDER_CLASS.equals(provider.getClass().getName());
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static Lock resolveWriteLock(Class<?> providersClass) {
        try {
            Field lockField = providersClass.getDeclaredField("writeLock");
            lockField.setAccessible(true);
            Object lock = lockField.get(null);
            return lock instanceof Lock l ? l : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public void buildTooltip(AbstractMonitorPart monitor, TooltipContext context, TooltipBuilder tooltip) {
        var displayed = monitor.getDisplayed();
        if (displayed != null) {
            tooltip.addLine(InGameTooltip.Showing.text().append(": ").append(displayed.getDisplayName()));
        }

        // 高级监控器没有"锁定"设定 —— 不输出 Locked/Unlocked；其它监控器保持 AE2 原行为
        if (!(monitor instanceof AdvancedThroughputMonitorPart)) {
            tooltip.addLine(monitor.isLocked() ? InGameTooltip.Locked.text() : InGameTooltip.Unlocked.text());
        }
    }
}
