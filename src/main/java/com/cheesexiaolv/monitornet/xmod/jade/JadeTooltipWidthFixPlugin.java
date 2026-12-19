package com.cheesexiaolv.monitornet.xmod.jade;

import appeng.api.parts.IPartHost;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.impl.Tooltip;

/**
 * 修复 AE2 线缆部件在 Jade 中右侧出现大块空白的问题（软依赖，零 Mixin）。
 *
 * <p>根因：Jade 的 {@code ModNameProvider.ForBlock}（priority 9999）先写入 {@code "Applied Energistics 2"}，
 * 随后 AE2 的 {@code ModNameProviderAdapter}（priority {@code Integer.MAX_VALUE}）调用
 * {@code tooltip.get(i, align)} → {@code Tooltip.Line#alignedElements(Align)}，该方法先执行 {@code sort()}
 * 并把较宽的旧尺寸缓存进 {@code Tooltip.Line.size}，之后原地 {@code line.set(...)} 替换为较短的附属模组名
 * （如 {@code "AE MonitorNet"}）却未调用 {@code markDirty()}，导致 {@code BoxElement#getSize()} 一直使用旧宽度。
 *
 * <p>本类仅由 Jade 通过 {@link WailaPlugin} 反射发现，模组内其余代码禁止引用，未安装 Jade 时不会被加载。
 */
@WailaPlugin
public class JadeTooltipWidthFixPlugin implements IWailaPlugin {

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.addTooltipCollectedCallback((box, accessor) -> {
            if (accessor instanceof BlockAccessor blockAccessor
                    && blockAccessor.getBlockEntity() instanceof IPartHost
                    && box.getTooltip() instanceof Tooltip impl) {
                for (Tooltip.Line line : impl.lines) {
                    line.markDirty();
                }
            }
        });
    }
}
