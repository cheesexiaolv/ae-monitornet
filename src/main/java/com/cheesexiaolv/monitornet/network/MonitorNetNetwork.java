package com.cheesexiaolv.monitornet.network;

import java.util.function.Consumer;

import com.cheesexiaolv.monitornet.AeMonitorNet;
import com.cheesexiaolv.monitornet.Logic.RemoteReturnTracker;
import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalMenu;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 模组自己的网络通道。
 *
 * <p>承载聚合监控终端的行数据载荷（{@link TerminalRowsPacket}）以及存储单元终端的分组快照与交互载荷
 * （{@link StorageUnitsPacket} / {@link StorageUnitActionPacket}）。
 */
@EventBusSubscriber(modid = AeMonitorNet.MODID, bus = Bus.MOD)
public final class MonitorNetNetwork {

    /** 协议版本：新增远程返回状态/动作包，协议号升至 "5"。 */
    private static final String PROTOCOL_VERSION = "5";

    private static Consumer<TerminalRowsPacket> clientHandler = message -> {
    };
    private static Consumer<StorageUnitsPacket> storageUnitsClientHandler = message -> {
    };
    private static Consumer<RemoteReturnStatePacket> remoteReturnClientHandler = message -> {
    };

    private MonitorNetNetwork() {
    }

    /** 客户端登记监控终端包处理器（只在客户端调用；服务端保持空实现）。 */
    public static void setClientHandler(Consumer<TerminalRowsPacket> handler) {
        clientHandler = handler == null ? message -> {
        } : handler;
    }

    /** 客户端登记存储单元终端包处理器（只在客户端调用；服务端保持空实现）。 */
    public static void setStorageUnitsClientHandler(Consumer<StorageUnitsPacket> handler) {
        storageUnitsClientHandler = handler == null ? message -> {
        } : handler;
    }

    /** 客户端登记远程返回状态包处理器（只在客户端调用；服务端保持空实现）。 */
    public static void setRemoteReturnClientHandler(Consumer<RemoteReturnStatePacket> handler) {
        remoteReturnClientHandler = handler == null ? message -> {
        } : handler;
    }

    /** 把监控终端行数据发给指定玩家。 */
    public static void sendToPlayer(ServerPlayer player, TerminalRowsPacket message) {
        PacketDistributor.sendToPlayer(player, message);
    }

    /** 把存储单元终端快照发给指定玩家。 */
    public static void sendUnitsToPlayer(ServerPlayer player, StorageUnitsPacket message) {
        PacketDistributor.sendToPlayer(player, message);
    }

    /** 客户端向服务端发送存储单元终端交互动作。 */
    public static void sendUnitActionToServer(StorageUnitActionPacket message) {
        PacketDistributor.sendToServer(message);
    }

    /** 服务端向客户端同步是否可从当前远程存储单元 UI 返回终端。 */
    public static void sendRemoteReturnState(ServerPlayer player, RemoteReturnStatePacket message) {
        PacketDistributor.sendToPlayer(player, message);
    }

    /** 客户端请求一键返回先前的存储单元终端。 */
    public static void sendReturnToUnitTerminal() {
        PacketDistributor.sendToServer(ReturnToUnitTerminalPacket.INSTANCE);
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION).optional();
        registrar.playToClient(TerminalRowsPacket.TYPE, TerminalRowsPacket.STREAM_CODEC,
                MonitorNetNetwork::handleClientPayload);
        registrar.playToClient(StorageUnitsPacket.TYPE, StorageUnitsPacket.STREAM_CODEC,
                MonitorNetNetwork::handleStorageUnitsClientPayload);
        registrar.playToClient(RemoteReturnStatePacket.TYPE, RemoteReturnStatePacket.STREAM_CODEC,
                MonitorNetNetwork::handleRemoteReturnStateClientPayload);
        registrar.playToServer(StorageUnitActionPacket.TYPE, StorageUnitActionPacket.STREAM_CODEC,
                MonitorNetNetwork::handleStorageUnitServerPayload);
        registrar.playToServer(ReturnToUnitTerminalPacket.TYPE, ReturnToUnitTerminalPacket.STREAM_CODEC,
                MonitorNetNetwork::handleReturnToUnitTerminalServerPayload);
    }

    private static void handleClientPayload(TerminalRowsPacket payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                clientHandler.accept(payload);
            }
        });
    }

    private static void handleStorageUnitsClientPayload(StorageUnitsPacket payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                storageUnitsClientHandler.accept(payload);
            }
        });
    }

    private static void handleStorageUnitServerPayload(StorageUnitActionPacket payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer
                    && serverPlayer.containerMenu instanceof StorageUnitTerminalMenu menu
                    && menu.containerId == payload.containerId()) {
                menu.handleUnitAction(serverPlayer, payload);
            }
        });
    }

    private static void handleRemoteReturnStateClientPayload(RemoteReturnStatePacket payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) {
                remoteReturnClientHandler.accept(payload);
            }
        });
    }

    private static void handleReturnToUnitTerminalServerPayload(ReturnToUnitTerminalPacket payload,
            IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                RemoteReturnTracker.returnToTerminal(serverPlayer);
            }
        });
    }
}
