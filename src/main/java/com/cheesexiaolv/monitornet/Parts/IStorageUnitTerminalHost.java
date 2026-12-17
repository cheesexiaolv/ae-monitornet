package com.cheesexiaolv.monitornet.Parts;

import javax.annotation.Nullable;

import appeng.api.inventories.InternalInventory;
import appeng.api.util.KeyTypeSelection;

/**
 * 存储单元终端（有线面板部件与无线手持终端）共用的显示与过滤设置宿主。
 */
public interface IStorageUnitTerminalHost {

    int getTerminalStyle();

    void setTerminalStyle(int styleOrdinal);

    /** 物品排序依据：0 = 数量，1 = 名称，2 = 模组。 */
    int getSortOrder();

    void setSortOrder(int sortOrdinal);

    /** 排序方向：0 = 正序（{@code ASCENDING}），1 = 逆序（{@code DESCENDING}）。 */
    int getSortDir();

    void setSortDir(int sortDirOrdinal);

    /** 存储单元排序方式：0 = 优先级降序，1 = 优先级升序，2 = 名称，3 = 存储种类数，4 = 槽位占用率。 */
    int getUnitSortOrder();

    void setUnitSortOrder(int unitSortOrdinal);

    /** 可见资源类型选择（复用 AE2 原生 {@link KeyTypeSelection}）。 */
    KeyTypeSelection getKeyTypeSelection();

    /** 有线终端提供 5 格视角元件槽；无线终端返回 {@code null}。 */
    @Nullable
    default InternalInventory getViewCellStorage() {
        return null;
    }
}
