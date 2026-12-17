package com.cheesexiaolv.monitornet.Logic;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.cheesexiaolv.monitornet.AeMonitorNet;
import com.cheesexiaolv.monitornet.network.MonitorNetNetwork;
import com.cheesexiaolv.monitornet.network.RemoteReturnStatePacket;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalMenu;

import appeng.menu.AEBaseMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuHostLocator;

/**
 * 服务端记录「玩家从存储单元终端远程打开了某个存储单元界面」的返回上下文，零 Mixin 实现一键返回终端。
 *
 * <p>生命周期：
 * <ul>
 *   <li>远程打开 AE2 存储单元界面成功时调用 {@link #remember} 记录来源菜单类型与定位器（兼容有线面板、
 *       手持无线终端、Curios 与 WUT 通用终端），并同步给客户端激活返回按钮；</li>
 *   <li>玩家在远程驱动器/存储总线界面里点 AE2 原生「优先级」再返回驱动器时，当前容器仍为 {@link AEBaseMenu}，
 *       返回上下文继续保留；</li>
 *   <li>玩家点击返回按钮调用 {@link #returnToTerminal} 直接 {@link MenuOpener#returnTo} 回到终端；</li>
 *   <li>玩家关闭容器回到世界或下线时自动清理，避免手动右键别的驱动器时误显返回按钮。</li>
 * </ul>
 */
@EventBusSubscriber(modid = AeMonitorNet.MODID)
public final class RemoteReturnTracker {

    private record Entry(MenuType<?> menuType, MenuHostLocator locator) {
    }

    private static final Map<UUID, Entry> ACTIVE = new ConcurrentHashMap<>();

    private RemoteReturnTracker() {
    }

    public static void remember(ServerPlayer player, MenuType<?> returnMenuType, MenuHostLocator returnLocator) {
        ACTIVE.put(player.getUUID(), new Entry(returnMenuType, returnLocator));
        MonitorNetNetwork.sendRemoteReturnState(player, new RemoteReturnStatePacket(true));
    }

    public static void clear(ServerPlayer player) {
        if (ACTIVE.remove(player.getUUID()) != null) {
            MonitorNetNetwork.sendRemoteReturnState(player, new RemoteReturnStatePacket(false));
        }
    }

    public static void returnToTerminal(ServerPlayer player) {
        Entry entry = ACTIVE.remove(player.getUUID());
        MonitorNetNetwork.sendRemoteReturnState(player, new RemoteReturnStatePacket(false));
        if (entry == null) {
            return;
        }
        MenuOpener.returnTo(entry.menuType(), player, entry.locator());
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player && ACTIVE.containsKey(player.getUUID())) {
            if (!(player.containerMenu instanceof AEBaseMenu)
                    || player.containerMenu instanceof StorageUnitTerminalMenu) {
                clear(player);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ACTIVE.remove(event.getEntity().getUUID());
    }
}
