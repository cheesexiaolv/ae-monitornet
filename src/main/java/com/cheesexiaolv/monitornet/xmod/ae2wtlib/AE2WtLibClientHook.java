package com.cheesexiaolv.monitornet.xmod.ae2wtlib;

import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalWirelessMenu;
import com.cheesexiaolv.monitornet.menu.ThroughputTerminalWirelessMenu;

import appeng.init.client.InitScreens;

import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * AE2WTLib 的客户端软依赖屏幕注册入口。
 */
public final class AE2WtLibClientHook {

    private AE2WtLibClientHook() {
    }

    public static void registerWirelessTerminalScreens(RegisterMenuScreensEvent event) {
        InitScreens.register(
                event,
                ThroughputTerminalWirelessMenu.TYPE,
                WutThroughputTerminalScreen::new,
                "/screens/throughput_terminal.json");
        InitScreens.register(
                event,
                StorageUnitTerminalWirelessMenu.TYPE,
                WutStorageUnitTerminalScreen::new,
                "/screens/storage_unit_terminal.json");
    }
}
