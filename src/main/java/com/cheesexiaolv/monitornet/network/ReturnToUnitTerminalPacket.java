package com.cheesexiaolv.monitornet.network;

import com.cheesexiaolv.monitornet.AeMonitorNet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 → 服务端：从远程打开的原版/AE2 存储单元界面一键返回先前的存储单元终端（有线或无线）。
 */
public record ReturnToUnitTerminalPacket() implements CustomPacketPayload {

    public static final ReturnToUnitTerminalPacket INSTANCE = new ReturnToUnitTerminalPacket();

    public static final CustomPacketPayload.Type<ReturnToUnitTerminalPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "return_to_unit_terminal"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ReturnToUnitTerminalPacket> STREAM_CODEC =
            StreamCodec.ofMember((pkt, buf) -> {
            }, buf -> INSTANCE);

    @Override
    public CustomPacketPayload.Type<ReturnToUnitTerminalPacket> type() {
        return TYPE;
    }
}
