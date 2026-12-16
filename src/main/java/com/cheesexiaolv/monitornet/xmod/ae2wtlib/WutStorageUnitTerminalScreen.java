package com.cheesexiaolv.monitornet.xmod.ae2wtlib;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.client.gui.WirelessStorageUnitTerminalScreen;
import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalWirelessMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import appeng.client.gui.style.ScreenStyle;

import de.mari_023.ae2wtlib.api.terminal.IUniversalTerminalCapable;
import de.mari_023.ae2wtlib.api.terminal.ItemWUT;
import de.mari_023.ae2wtlib.api.terminal.WTMenuHost;

/**
 * 感知通用无线终端（WUT）的无线存储单元终端界面（支持左侧终端切换轮盘与终端热键切换）。
 */
public class WutStorageUnitTerminalScreen extends WirelessStorageUnitTerminalScreen
        implements IUniversalTerminalCapable {

    @Nullable
    private final WTMenuHost host;

    public WutStorageUnitTerminalScreen(StorageUnitTerminalWirelessMenu menu, Inventory playerInventory,
            Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);

        var wirelessHost = menu.getWirelessMenuHost();
        this.host = wirelessHost instanceof WTMenuHost wtMenuHost ? wtMenuHost : null;

        if (this.host != null && menu.getTerminalStack().getItem() instanceof ItemWUT) {
            addToLeftToolbar(cycleTerminalButton());
        }
    }

    @Override
    public WTMenuHost getHost() {
        if (this.host == null) {
            throw new IllegalStateException("WutStorageUnitTerminalScreen was opened without a WTMenuHost");
        }
        return this.host;
    }

    @Override
    public void storeState() {
        storeSearchState();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (super.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return this.host != null && checkForTerminalKeys(keyCode, scanCode);
    }
}
