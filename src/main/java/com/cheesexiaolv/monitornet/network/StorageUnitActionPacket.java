package com.cheesexiaolv.monitornet.network;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.AeMonitorNet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import appeng.api.stacks.AEKey;

/**
 * 客户端 → 服务端：存储单元终端的交互数据包（存取物品、装卸流体容器、折叠/展开分组、世界定位、远程打开 UI / 改优先级）。
 */
public record StorageUnitActionPacket(int containerId, byte action, int unitId, int arg, @Nullable AEKey key)
        implements CustomPacketPayload {

    public StorageUnitActionPacket(int containerId, byte action, int unitId, @Nullable AEKey key) {
        this(containerId, action, unitId, 0, key);
    }

    public static final CustomPacketPayload.Type<StorageUnitActionPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "storage_unit_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StorageUnitActionPacket> STREAM_CODEC =
            StreamCodec.ofMember(StorageUnitActionPacket::write, StorageUnitActionPacket::decode);

    /** 左键：光标空则从该单元取一组，光标非空则整叠定向存入。 */
    public static final byte ACTION_LEFT_CLICK = 0;
    /** 右键：光标空则从该单元取半组，光标非空则定向存入 1 个。 */
    public static final byte ACTION_RIGHT_CLICK = 1;
    /** Shift + 左键：从该单元取一组直接塞进玩家背包。 */
    public static final byte ACTION_SHIFT_LEFT = 2;
    /** Shift + 右键 或 Shift + 滚轮上滚：从该单元取 1 个到光标。 */
    public static final byte ACTION_PICKUP_SINGLE = 3;
    /** Shift + 滚轮下滚（持物时）：从光标定向存 1 个进目标单元。 */
    public static final byte ACTION_INSERT_SINGLE = 4;
    /** 持流体容器交互：装满手持桶/罐（左键单次、Shift 批量）。 */
    public static final byte ACTION_FILL_CONTAINER = 5;
    public static final byte ACTION_FILL_CONTAINER_ALL = 6;
    /** 持流体容器交互：倒空手持桶/罐进入目标单元（右键单次、Shift+右键批量）。 */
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
    /** 远程打开 AE2 / AE2 体系存储单元的原生界面。 */
    public static final byte ACTION_OPEN_UNIT_UI = 13;
    /** 远程修改目标存储单元的优先级（arg = 新优先级整数值）。 */
    public static final byte ACTION_SET_PRIORITY = 14;

    @Override
    public CustomPacketPayload.Type<StorageUnitActionPacket> type() {
        return TYPE;
    }

    public void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.containerId);
        buf.writeByte(this.action);
        buf.writeVarInt(this.unitId);
        buf.writeInt(this.arg);
        AEKey.writeOptionalKey(buf, this.key);
    }

    public static StorageUnitActionPacket decode(RegistryFriendlyByteBuf buf) {
        int containerId = buf.readVarInt();
        byte action = buf.readByte();
        int unitId = buf.readVarInt();
        int arg = buf.readInt();
        AEKey key = AEKey.readOptionalKey(buf);
        return new StorageUnitActionPacket(containerId, action, unitId, arg, key);
    }
}
