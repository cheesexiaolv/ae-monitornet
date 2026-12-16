package com.cheesexiaolv.monitornet.xmod.ae2wtlib;

import com.cheesexiaolv.monitornet.AeMonitorNet;
import com.cheesexiaolv.monitornet.Init.ModItems;
import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalWirelessMenu;
import com.cheesexiaolv.monitornet.menu.ThroughputTerminalWirelessMenu;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import appeng.core.AELog;

import de.mari_023.ae2wtlib.api.gui.Icon;
import de.mari_023.ae2wtlib.api.registration.AddTerminalEvent;
import de.mari_023.ae2wtlib.api.registration.WTDefinition;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;

/**
 * 所有 AE2WTLib（无线通用终端 / WUT）API 调用集中在这里（仅在安装了 AE2WTLib 时由 {@link AE2WtLibPlugin} 加载）。
 */
public final class AE2WtLibHook {

    /** 无线存储监控终端在 WUT 中的 ID 与热键。 */
    public static final String TERMINAL_ID = "throughput";
    public static final String HOTKEY_ID = "wireless_" + TERMINAL_ID + "_terminal";

    /** 无线存储单元终端在 WUT 中的 ID 与热键。 */
    public static final String STORAGE_UNIT_TERMINAL_ID = "storage_unit";
    public static final String STORAGE_UNIT_HOTKEY_ID = "wireless_" + STORAGE_UNIT_TERMINAL_ID + "_terminal";

    private static boolean registrationRequested;

    private AE2WtLibHook() {
    }

    public static Item createUniversalTerminalItem() {
        return new UniversalThroughputTerminalItem();
    }

    public static Item createUniversalStorageUnitTerminalItem() {
        return new UniversalStorageUnitTerminalItem();
    }

    public static void registerTerminals() {
        if (registrationRequested) {
            return;
        }
        registrationRequested = true;

        if (AddTerminalEvent.didRun()) {
            AELog.error("AE MonitorNet: AE2WTLib already ran terminal registration before we could hook into it");
            return;
        }

        AddTerminalEvent.register(event -> {
            registerThroughputTerminal(event);
            registerStorageUnitTerminal(event);
        });
    }

    private static void registerThroughputTerminal(AddTerminalEvent event) {
        if (WTDefinition.exists(TERMINAL_ID)) {
            AELog.warn("AE MonitorNet: AE2WTLib terminal id '%s' is already taken by %s; skipping",
                    TERMINAL_ID, WTDefinition.of(TERMINAL_ID).item().getDescriptionId());
            return;
        }
        if (!(ModItems.wirelessTerminal() instanceof ItemWT item)) {
            AELog.warn("AE MonitorNet: wireless_throughput_terminal is not an ItemWT; skipping WUT registration");
            return;
        }
        Icon icon = new Icon(0, 0, 16, 16,
                new Icon.Texture(
                        ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "textures/item/wireless_tab_icon.png"),
                        16, 16));
        event.builder(TERMINAL_ID, ThroughputTerminalWirelessMenuHost::new,
                        ThroughputTerminalWirelessMenu.TYPE, item, icon)
                .hotkeyName(HOTKEY_ID)
                .addTerminal();
        AELog.info("AE MonitorNet: registered terminal '%s' (hotkey '%s') into AE2WTLib: %s",
                TERMINAL_ID, HOTKEY_ID, WTDefinition.exists(TERMINAL_ID));
    }

    private static void registerStorageUnitTerminal(AddTerminalEvent event) {
        if (WTDefinition.exists(STORAGE_UNIT_TERMINAL_ID)) {
            AELog.warn("AE MonitorNet: AE2WTLib terminal id '%s' is already taken by %s; skipping",
                    STORAGE_UNIT_TERMINAL_ID, WTDefinition.of(STORAGE_UNIT_TERMINAL_ID).item().getDescriptionId());
            return;
        }
        if (!(ModItems.wirelessStorageUnitTerminal() instanceof ItemWT item)) {
            AELog.warn("AE MonitorNet: wireless_storage_unit_terminal is not an ItemWT; skipping WUT registration");
            return;
        }
        Icon icon = new Icon(0, 0, 16, 16,
                new Icon.Texture(
                        ResourceLocation.fromNamespaceAndPath(
                                AeMonitorNet.MODID, "textures/item/wireless_unit_tab_icon.png"),
                        16, 16));
        event.builder(STORAGE_UNIT_TERMINAL_ID, StorageUnitTerminalWirelessMenuHost::new,
                        StorageUnitTerminalWirelessMenu.TYPE, item, icon)
                .hotkeyName(STORAGE_UNIT_HOTKEY_ID)
                .addTerminal();
        AELog.info("AE MonitorNet: registered terminal '%s' (hotkey '%s') into AE2WTLib: %s",
                STORAGE_UNIT_TERMINAL_ID, STORAGE_UNIT_HOTKEY_ID, WTDefinition.exists(STORAGE_UNIT_TERMINAL_ID));
    }
}
