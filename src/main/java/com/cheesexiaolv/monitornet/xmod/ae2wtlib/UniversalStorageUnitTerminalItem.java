package com.cheesexiaolv.monitornet.xmod.ae2wtlib;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalWirelessMenu;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

import appeng.core.AELog;
import appeng.helpers.WirelessTerminalMenuHost;
import appeng.menu.locator.ItemMenuHostLocator;

import de.mari_023.ae2wtlib.api.registration.WTDefinition;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;

/**
 * 安装了 AE2WTLib 时使用的无线 ME 存储单元终端物品（支持并入无线通用终端 WUT）。
 */
public class UniversalStorageUnitTerminalItem extends ItemWT {

    private static boolean loggedMissingDefinition;

    @Override
    protected String getOrCreateDescriptionId() {
        return "item.ae_monitornet.wireless_storage_unit_terminal";
    }

    @Override
    public MenuType<?> getMenuType(ItemMenuHostLocator locator, Player player) {
        return StorageUnitTerminalWirelessMenu.TYPE;
    }

    @Override
    public MenuType<?> getMenuType() {
        return StorageUnitTerminalWirelessMenu.TYPE;
    }

    @Nullable
    @Override
    public WirelessTerminalMenuHost<?> getMenuHost(Player player, ItemMenuHostLocator locator,
            @Nullable BlockHitResult hitResult) {
        ItemStack stack = locator.locateItem(player);
        if (WTDefinition.ofOrNull(stack) == null) {
            if (!loggedMissingDefinition) {
                loggedMissingDefinition = true;
                AELog.warn("AE MonitorNet: %s has no registered AE2WTLib terminal definition; opening it with the "
                        + "plain wireless menu host (no terminal switcher)", stack.getItem().getDescriptionId());
            }
            return new StorageUnitTerminalWirelessMenuHost((ItemWT) stack.getItem(), player, locator,
                    (p, subMenu) -> tryOpen(p, locator, true));
        }
        return super.getMenuHost(player, locator, hitResult);
    }
}
