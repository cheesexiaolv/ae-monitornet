package com.cheesexiaolv.monitornet.network;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.AeMonitorNet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import appeng.api.stacks.AEKey;

/**
 * 客户端 → 服务端：存储单元终端的交互数据包（存取物品、装卸流体容器、折叠/展开分组、世界定位）。
 *
 * <p>直接通过 {@link RegistryFriendlyByteBuf} 序列化 {@link AEKey}，完整保留带自定义
 * DataComponents 的物品、流体及第三方扩展资源类型。
 */
public record StorageUnitActionPacket(int containerId, byte action, int unitId, @Nullable AEKey key)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<StorageUnitActionPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "storage_unit_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StorageUnitActionPacket> STREAM_CODEC =
            StreamCodec.ofMember(StorageUnitActionPacket::write, StorageUnitActionPacket::decode);

    /** 左键：光标空则从该单元取一组，光标非空则整叠存入网络。 */
    public static final byte ACTION_LEFT_CLICK = 0;
    /** 右键：光标空则从该单元取半组，光标非空则存入 1 个到网络。 */
    public static final byte ACTION_RIGHT_CLICK = 1;
    /** Shift + 左键：从该单元取一组直接塞进玩家背包。 */
    public static final byte ACTION_SHIFT_LEFT = 2;
    /** Shift + 右键 或 滚轮上滚：从该单元取 1 个到光标。 */
    public static final byte ACTION_PICKUP_SINGLE = 3;
    /** 滚轮下滚（持物时）：从光标存 1 个进网络。 */
    public static final byte ACTION_INSERT_SINGLE = 4;
    /** 持流体容器交互：装满手持桶/罐（左键单次、Shift 批量）。 */
    public static final byte ACTION_FILL_CONTAINER = 5;
    public static final byte ACTION_FILL_CONTAINER_ALL = 6;
    /** 持流体容器交互：倒空手持桶/罐进入网络（右键单桶、左键全部）。 */
    public static final byte ACTION_EMPTY_CONTAINER = 7;
    public static final byte ACTION_EMPTY_CONTAINER_ALL = 8;
    /** 创造模式中键克隆一组。 */
    public static final byte ACTION_CREATIVE_CLONE = 9;
    /** 切换分组折叠态（unitId >= 0 切换单组；-1 全部折叠；-2 全部展开）。 */
    public static final byte ACTION_TOGGLE_COLLAPSE = 10;
    /** 世界高亮定位该存储单元。 */
    public static final byte ACTION_LOCATE = 11;
    /** 客户端搜索激活状态变更（unitId: 1=搜索中需下发全部组条目，0=按折叠态节流）。 */
    public static final byte ACTION_SET_SEARCH_ACTIVE = 12;

    @Override
    public CustomPacketPayload.Type<StorageUnitActionPacket> type() {
        return TYPE;
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.containerId);
        buf.writeByte(this.action);
        buf.writeVarInt(this.unitId);
        AEKey.writeOptionalKey(buf, this.key);
    }

    public static StorageUnitActionPacket decode(RegistryFriendlyByteBuf buf) {
        int containerId = buf.readVarInt();
        byte action = buf.readByte();
        int unitId = buf.readVarInt();
        AEKey key = AEKey.readOptionalKey(buf);
        return new StorageUnitActionPacket(containerId, action, unitId, key);
    }
}
