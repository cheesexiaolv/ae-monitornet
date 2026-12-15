package com.cheesexiaolv.monitornet.client.gui;

import com.cheesexiaolv.monitornet.menu.ThroughputTerminalWirelessMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.UpgradesPanel;
import appeng.menu.SlotSemantics;

/**
 * 无线聚合吞吐终端的客户端界面。
 *
 * <p>版式与有线版相同（同一张贴图、同一份样式 JSON、同一套绘制代码），额外挂上无线终端的升级槽面板
 * （能量卡 / AE2WTLib 量子桥接卡），位置由 {@code common/common.json} 的 {@code widgets.upgrades} 提供。
 */
public class WirelessThroughputTerminalScreen extends ThroughputTerminalScreen<ThroughputTerminalWirelessMenu> {

    public WirelessThroughputTerminalScreen(ThroughputTerminalWirelessMenu menu, Inventory playerInventory,
            Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);
        var host = menu.getWirelessMenuHost();
        this.widgets.add("upgrades", host != null
                ? new UpgradesPanel(menu.getSlots(SlotSemantics.UPGRADE), host)
                : new UpgradesPanel(menu.getSlots(SlotSemantics.UPGRADE)));
    }
}
