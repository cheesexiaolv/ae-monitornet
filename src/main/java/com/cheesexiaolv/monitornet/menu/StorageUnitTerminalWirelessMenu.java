package com.cheesexiaolv.monitornet.menu;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.Items.WirelessStorageUnitSettings;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import appeng.helpers.WirelessTerminalMenuHost;
import appeng.menu.implementations.MenuTypeBuilder;

/**
 * 无线 ME 存储单元终端的服务端菜单。
 */
public class StorageUnitTerminalWirelessMenu extends StorageUnitTerminalMenu {

    @SuppressWarnings("rawtypes")
    public static final MenuType<StorageUnitTerminalWirelessMenu> TYPE = MenuTypeBuilder
            .create(StorageUnitTerminalWirelessMenu::new, WirelessTerminalMenuHost.class)
            .withMenuTitle(host -> Component.translatable("item.ae_monitornet.wireless_storage_unit_terminal"))
            .build("wireless_storage_unit_terminal");

    @SuppressWarnings("rawtypes")
    public StorageUnitTerminalWirelessMenu(int id, Inventory playerInventory, WirelessTerminalMenuHost host) {
        super(TYPE, id, playerInventory, host, new WirelessStorageUnitSettings(host.getItemStack()));
        setupUpgrades(host.getUpgrades());
    }

    public ItemStack getTerminalStack() {
        return itemMenuHost == null ? ItemStack.EMPTY : itemMenuHost.getItemStack();
    }

    @Override
    protected MenuType<?> returnMenuType() {
        return TYPE;
    }

    @Nullable
    public WirelessTerminalMenuHost<?> getWirelessMenuHost() {
        return itemMenuHost instanceof WirelessTerminalMenuHost<?> host ? host : null;
    }
}
