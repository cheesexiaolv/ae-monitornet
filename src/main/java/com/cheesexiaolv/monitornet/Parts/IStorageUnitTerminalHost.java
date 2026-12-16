package com.cheesexiaolv.monitornet.Parts;

import javax.annotation.Nullable;

import appeng.api.inventories.InternalInventory;

/**
 * 存储单元终端（有线面板部件与无线手持终端）共用的显示与过滤设置宿主。
 */
public interface IStorageUnitTerminalHost {

    int getTerminalStyle();

    void setTerminalStyle(int styleOrdinal);

    /** 排序依据：0 = 数量，1 = 名称，2 = 模组。 */
    int getSortOrder();

    void setSortOrder(int sortOrdinal);

    /** 排序方向：0 = 正序（{@code ASCENDING}），1 = 逆序（{@code DESCENDING}）。 */
    int getSortDir();

    void setSortDir(int sortDirOrdinal);

    /** 类型过滤：空串表示全部类型，非空为目标 {@code AEKeyType#getId()} 字符串（如 {@code ae2:i}）。 */
    String getTypeFilter();

    void setTypeFilter(String keyTypeId);

    /** 有线终端提供 5 格视角元件槽；无线终端返回 {@code null}。 */
    @Nullable
    default InternalInventory getViewCellStorage() {
        return null;
    }
}
