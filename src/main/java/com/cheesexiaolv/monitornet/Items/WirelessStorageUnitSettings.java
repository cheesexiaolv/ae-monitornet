package com.cheesexiaolv.monitornet.Items;

import java.util.function.Consumer;

import com.cheesexiaolv.monitornet.Logic.TerminalSettingsNbt;
import com.cheesexiaolv.monitornet.Parts.IStorageUnitTerminalHost;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * 无线存储单元终端在物品 {@code CUSTOM_DATA} 上的设置存取实现。
 */
public final class WirelessStorageUnitSettings implements IStorageUnitTerminalHost {

    private static final String KEY_STYLE = "ae_monitornetUnitStyle";
    private static final String KEY_SORT = "ae_monitornetUnitSort";
    private static final String KEY_SORT_DIR = "ae_monitornetUnitSortDir";
    private static final String KEY_TYPE_FILTER = "ae_monitornetUnitTypeFilter";

    private final ItemStack stack;

    public WirelessStorageUnitSettings(ItemStack stack) {
        this.stack = stack;
    }

    @Override
    public int getTerminalStyle() {
        CustomData custom = this.stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = custom.getUnsafe();
        return tag.contains(KEY_STYLE)
                ? Math.max(0, Math.min(3, tag.getInt(KEY_STYLE)))
                : TerminalSettingsNbt.DEFAULT_STYLE;
    }

    @Override
    public void setTerminalStyle(int styleOrdinal) {
        int clamped = Math.max(0, Math.min(3, styleOrdinal));
        mutate(tag -> tag.putInt(KEY_STYLE, clamped));
    }

    @Override
    public int getSortOrder() {
        CustomData custom = this.stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = custom.getUnsafe();
        return tag.contains(KEY_SORT) ? Math.max(0, Math.min(2, tag.getInt(KEY_SORT))) : 0;
    }

    @Override
    public void setSortOrder(int sortOrdinal) {
        int clamped = Math.max(0, Math.min(2, sortOrdinal));
        mutate(tag -> tag.putInt(KEY_SORT, clamped));
    }

    @Override
    public int getSortDir() {
        CustomData custom = this.stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = custom.getUnsafe();
        return tag.contains(KEY_SORT_DIR) && tag.getInt(KEY_SORT_DIR) == 1 ? 1 : 0;
    }

    @Override
    public void setSortDir(int sortDirOrdinal) {
        int clamped = sortDirOrdinal == 1 ? 1 : 0;
        mutate(tag -> tag.putInt(KEY_SORT_DIR, clamped));
    }

    @Override
    public String getTypeFilter() {
        CustomData custom = this.stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = custom.getUnsafe();
        return tag.contains(KEY_TYPE_FILTER) ? tag.getString(KEY_TYPE_FILTER) : "";
    }

    @Override
    public void setTypeFilter(String keyTypeId) {
        String val = keyTypeId == null ? "" : keyTypeId;
        mutate(tag -> {
            if (val.isEmpty()) {
                tag.remove(KEY_TYPE_FILTER);
            } else {
                tag.putString(KEY_TYPE_FILTER, val);
            }
        });
    }

    private void mutate(Consumer<CompoundTag> edit) {
        CustomData.update(DataComponents.CUSTOM_DATA, this.stack, edit);
    }
}
