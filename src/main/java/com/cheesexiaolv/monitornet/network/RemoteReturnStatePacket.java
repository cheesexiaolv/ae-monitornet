package com.cheesexiaolv.monitornet.network;

import com.cheesexiaolv.monitornet.AeMonitorNet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：通知客户端当前远程打开的存储单元界面是否允许一键返回存储单元终端。
 */
public record RemoteReturnStatePacket(boolean active) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<RemoteReturnStatePacket> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "remote_return_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RemoteReturnStatePacket> STREAM_CODEC =
            StreamCodec.ofMember(RemoteReturnStatePacket::write, RemoteReturnStatePacket::decode);

    @Override
    public CustomPacketPayload.Type<RemoteReturnStatePacket> type() {
        return TYPE;
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(this.active);
    }

    public static RemoteReturnStatePacket decode(RegistryFriendlyByteBuf buf) {
        return new RemoteReturnStatePacket(buf.readBoolean());
    }
}
