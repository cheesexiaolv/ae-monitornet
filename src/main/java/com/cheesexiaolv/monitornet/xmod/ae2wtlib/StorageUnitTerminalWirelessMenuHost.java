package com.cheesexiaolv.monitornet.xmod.ae2wtlib;

import java.util.function.BiConsumer;

import com.cheesexiaolv.monitornet.Init.ModItems;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import appeng.menu.ISubMenu;
import appeng.menu.locator.ItemMenuHostLocator;

import de.mari_023.ae2wtlib.api.terminal.ItemWT;
import de.mari_023.ae2wtlib.api.terminal.WTMenuHost;

/**
 * WUT 用的无线存储单元终端宿主（支持量子桥接卡与热键关闭，返回主菜单图标为存储单元终端）。
 */
public class StorageUnitTerminalWirelessMenuHost extends WTMenuHost {

    public StorageUnitTerminalWirelessMenuHost(ItemWT item, Player player, ItemMenuHostLocator locator,
            BiConsumer<Player, ISubMenu> returnToMainMenu) {
        super(item, player, locator, returnToMainMenu);
    }

    @Override
    public ItemStack getMainMenuIcon() {
        return new ItemStack(ModItems.STORAGE_UNIT_TERMINAL.get());
    }
}
