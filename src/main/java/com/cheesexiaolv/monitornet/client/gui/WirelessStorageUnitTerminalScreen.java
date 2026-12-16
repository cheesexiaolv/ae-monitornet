package com.cheesexiaolv.monitornet.client.gui;

import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalWirelessMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.UpgradesPanel;
import appeng.menu.SlotSemantics;

/**
 * 无线 ME 存储单元终端的客户端界面（右侧挂载无线终端升级卡槽：能量卡 / AE2WTLib 量子桥接卡）。
 */
public class WirelessStorageUnitTerminalScreen extends StorageUnitTerminalScreen<StorageUnitTerminalWirelessMenu> {

    public WirelessStorageUnitTerminalScreen(StorageUnitTerminalWirelessMenu menu, Inventory playerInventory,
            Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);
        var host = menu.getWirelessMenuHost();
        this.widgets.add("upgrades", host != null
                ? new UpgradesPanel(menu.getSlots(SlotSemantics.UPGRADE), host)
                : new UpgradesPanel(menu.getSlots(SlotSemantics.UPGRADE)));
    }
}
