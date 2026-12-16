package com.cheesexiaolv.monitornet.network;

import java.util.ArrayList;
import java.util.List;

import com.cheesexiaolv.monitornet.AeMonitorNet;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import appeng.api.stacks.AEKey;

/**
 * 服务端 → 客户端：存储单元终端的分组快照同步包。
 */
public record StorageUnitsPacket(List<StorageUnitSnapshot.Unit> units) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<StorageUnitsPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "storage_units"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StorageUnitsPacket> STREAM_CODEC =
            StreamCodec.ofMember(StorageUnitsPacket::write, StorageUnitsPacket::decode);

    @Override
    public CustomPacketPayload.Type<StorageUnitsPacket> type() {
        return TYPE;
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.units.size());
        for (var unit : this.units) {
            buf.writeVarInt(unit.unitId());
            AEKey.writeOptionalKey(buf, unit.icon());
            buf.writeUtf(unit.title(), 256);
            buf.writeBoolean(unit.hasPos());
            if (unit.hasPos()) {
                buf.writeBlockPos(unit.pos());
                buf.writeUtf(unit.dimension(), 128);
            }
            buf.writeVarInt(unit.priority());
            buf.writeVarInt(unit.usedSlots());
            buf.writeVarInt(unit.totalSlots());
            buf.writeByte(unit.fullnessState());
            buf.writeVarInt(unit.totalTypes());
            buf.writeBoolean(unit.collapsed());
            buf.writeBoolean(unit.truncated());
            buf.writeBoolean(unit.canOpenUi());
            buf.writeBoolean(unit.canEditPriority());
            buf.writeVarInt(unit.entries().size());
            for (var entry : unit.entries()) {
                AEKey.writeKey(buf, entry.key());
                buf.writeVarLong(entry.amount());
            }
        }
    }

    public static StorageUnitsPacket decode(RegistryFriendlyByteBuf buf) {
        int unitCount = buf.readVarInt();
        List<StorageUnitSnapshot.Unit> units = new ArrayList<>(unitCount);
        for (int i = 0; i < unitCount; i++) {
            int unitId = buf.readVarInt();
            AEKey icon = AEKey.readOptionalKey(buf);
            String title = buf.readUtf(256);
            boolean hasPos = buf.readBoolean();
            BlockPos pos = hasPos ? buf.readBlockPos() : BlockPos.ZERO;
            String dimension = hasPos ? buf.readUtf(128) : "";
            int priority = buf.readVarInt();
            int usedSlots = buf.readVarInt();
            int totalSlots = buf.readVarInt();
            int fullnessState = buf.readByte();
            int totalTypes = buf.readVarInt();
            boolean collapsed = buf.readBoolean();
            boolean truncated = buf.readBoolean();
            boolean canOpenUi = buf.readBoolean();
            boolean canEditPriority = buf.readBoolean();
            int entryCount = buf.readVarInt();
            List<StorageUnitSnapshot.Entry> entries = new ArrayList<>(entryCount);
            for (int e = 0; e < entryCount; e++) {
                AEKey key = AEKey.readKey(buf);
                long amount = buf.readVarLong();
                entries.add(new StorageUnitSnapshot.Entry(key, amount));
            }
            units.add(new StorageUnitSnapshot.Unit(
                    unitId, icon, title, pos, dimension, hasPos,
                    priority, usedSlots, totalSlots, fullnessState, totalTypes,
                    collapsed, truncated, canOpenUi, canEditPriority, List.copyOf(entries)));
        }
        return new StorageUnitsPacket(List.copyOf(units));
    }
}
