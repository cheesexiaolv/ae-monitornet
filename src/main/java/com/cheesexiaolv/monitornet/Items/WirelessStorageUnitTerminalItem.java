package com.cheesexiaolv.monitornet.Items;

import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalWirelessMenu;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item.Properties;

import appeng.items.tools.powered.WirelessTerminalItem;

/**
 * 无线 ME 存储单元终端（未安装 AE2WTLib 时使用的纯 AE2 无线终端基类）。
 */
public class WirelessStorageUnitTerminalItem extends WirelessTerminalItem {

    private static final double POWER_CAPACITY = 1_600_000.0;

    public WirelessStorageUnitTerminalItem(Properties properties) {
        super(() -> POWER_CAPACITY, properties);
    }

    @Override
    protected String getOrCreateDescriptionId() {
        return "item.ae_monitornet.wireless_storage_unit_terminal";
    }

    @Override
    public MenuType<?> getMenuType() {
        return StorageUnitTerminalWirelessMenu.TYPE;
    }
}
