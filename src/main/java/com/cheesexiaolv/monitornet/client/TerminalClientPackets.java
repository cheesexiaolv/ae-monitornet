package com.cheesexiaolv.monitornet.client;

import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalMenu;
import com.cheesexiaolv.monitornet.menu.ThroughputTerminalMenu;
import com.cheesexiaolv.monitornet.network.StorageUnitsPacket;
import com.cheesexiaolv.monitornet.network.TerminalRowsPacket;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 终端系列界面的客户端收包入口。
 */
@OnlyIn(Dist.CLIENT)
public final class TerminalClientPackets {

    private TerminalClientPackets() {
    }

    public static void handle(TerminalRowsPacket message) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }

        // 世界高亮：与菜单无关，直接登记（这样关掉终端界面也照样画）
        if (message.mode() == TerminalRowsPacket.MODE_HIGHLIGHT) {
            ClientHighlights.show(message.highlightPos(),
                    ClientHighlights.parseDimension(message.highlightDimension()),
                    message.highlightTicks());
            return;
        }

        if (minecraft.player.containerMenu instanceof ThroughputTerminalMenu menu) {
            menu.applyRowsPacket(message);
        }
    }

    public static void handleStorageUnits(StorageUnitsPacket message) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        if (minecraft.player.containerMenu instanceof StorageUnitTerminalMenu menu) {
            menu.applyUnitsPacket(message);
        }
    }
}
