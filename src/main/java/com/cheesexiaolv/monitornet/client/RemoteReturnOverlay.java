package com.cheesexiaolv.monitornet.client;

import com.cheesexiaolv.monitornet.AeMonitorNet;
import com.cheesexiaolv.monitornet.Init.ModItems;
import com.cheesexiaolv.monitornet.client.gui.StorageUnitTerminalScreen;
import com.cheesexiaolv.monitornet.network.MonitorNetNetwork;
import com.cheesexiaolv.monitornet.network.RemoteReturnStatePacket;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import appeng.client.Point;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.implementations.PriorityScreen;
import appeng.client.gui.style.WidgetStyle;
import appeng.client.gui.widgets.TabButton;

import javax.annotation.Nullable;

/**
 * 零 Mixin 客户端覆盖层：当玩家从存储单元终端远程打开某个 AE2 存储单元界面（驱动器 / ME 箱子 / 存储总线等）时，
 * 在其右上角合适位置动态挂出一个「返回 ME存储单元终端」标签按钮。
 */
@EventBusSubscriber(modid = AeMonitorNet.MODID, value = Dist.CLIENT)
public final class RemoteReturnOverlay {

    private static boolean returnAvailable;
    @Nullable
    private static Screen attachedScreen;

    private RemoteReturnOverlay() {
    }

    public static void onStatePacket(RemoteReturnStatePacket packet) {
        returnAvailable = packet.active();
        if (!returnAvailable) {
            attachedScreen = null;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AEBaseScreen<?> screen
                && !(screen instanceof StorageUnitTerminalScreen<?>)
                && !(screen instanceof PriorityScreen)
                && screen != attachedScreen) {
            // 兜底：若服务端打开屏幕包早于状态包抵达，重建控件以立即挂出返回按钮
            screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        }
    }

    @SubscribeEvent
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        if (!returnAvailable || !(event.getScreen() instanceof AEBaseScreen<?> screen)) {
            return;
        }
        if (screen instanceof StorageUnitTerminalScreen<?>) {
            returnAvailable = false;
            attachedScreen = null;
            return;
        }
        if (screen instanceof PriorityScreen) {
            return;
        }

        int x = screen.getGuiLeft() + screen.getXSize() - 24;
        int y = screen.getGuiTop() - 5;
        try {
            WidgetStyle prio = screen.getStyle().getWidget("openPriority");
            Point resolved = prio.resolve(new Rect2i(
                    screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize(), screen.getYSize()));
            x = resolved.getX() - 22;
            y = resolved.getY();
        } catch (IllegalStateException ignored) {
            // 该界面没有 openPriority 按钮时，直接占用默认右上角位置
        }

        TabButton returnBtn = new TabButton(
                new ItemStack(ModItems.STORAGE_UNIT_TERMINAL.get()),
                Component.translatable("gui.ae_monitornet.unit_terminal.return_back"),
                btn -> MonitorNetNetwork.sendReturnToUnitTerminal());
        returnBtn.setPosition(x, y);
        returnBtn.setSize(20, 20);
        event.addListener(returnBtn);
        attachedScreen = screen;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (returnAvailable && Minecraft.getInstance().screen == null) {
            returnAvailable = false;
            attachedScreen = null;
        }
    }
}
