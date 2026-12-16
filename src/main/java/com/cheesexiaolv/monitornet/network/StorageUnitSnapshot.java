package com.cheesexiaolv.monitornet.network;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;

import appeng.api.stacks.AEKey;

/**
 * 存储单元终端的服务端快照数据（按存储挂载宿主分组：驱动器、ME 箱子、存储总线、多方块存储等）。
 */
public final class StorageUnitSnapshot {

    /** 单条资源记录（该存储单元内的真实数量）。 */
    public record Entry(AEKey key, long amount) {
    }

    /**
     * 一个存储单元（对应网络中一个 {@code IStorageProvider} 节点）。
     *
     * @param unitId          本会话内的稳定单元 ID（增删/重排不串组）
     * @param icon            代表图标（由节点 {@code getVisualRepresentation()} 提供，可为 null）
     * @param title           显示名称（自定义名、机器名，或「存储总线 · 容器名」）
     * @param pos             世界坐标
     * @param dimension       维度 ID（空串表示未知）
     * @param hasPos          是否有可定位的实体坐标
     * @param priority        存储优先级
     * @param usedSlots       已挂载槽数 / 子存储数
     * @param totalSlots      总槽数（驱动器 10、箱子 1；非槽位式存储为 0）
     * @param fullnessState   槽位状态（-1=通用/外部存储 0=正常绿 1=类型满/半满橙 2=字节满红）
     * @param totalTypes      该单元内包含的不同资源种类总数
     * @param collapsed       当前是否处于折叠态（折叠时 entries 为空以节省带宽）
     * @param truncated       条目数超过单组网络包上限时为 true
     * @param canOpenUi       是否支持远程打开原生配置界面（AE2 / AE2 体系存储单元为 true，NeoECO 等特殊单元为 false）
     * @param canEditPriority 是否实现 {@code IPriorityHost}、支持远程修改存储优先级
     * @param entries         该单元内的资源列表
     */
    public record Unit(
            int unitId,
            @Nullable AEKey icon,
            String title,
            BlockPos pos,
            String dimension,
            boolean hasPos,
            int priority,
            int usedSlots,
            int totalSlots,
            int fullnessState,
            int totalTypes,
            boolean collapsed,
            boolean truncated,
            boolean canOpenUi,
            boolean canEditPriority,
            List<Entry> entries) {
    }

    private StorageUnitSnapshot() {
    }
}
