package com.cheesexiaolv.monitornet.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.cheesexiaolv.monitornet.Logic.TerminalSettings;
import com.cheesexiaolv.monitornet.Logic.TerminalSettingsNbt;
import com.cheesexiaolv.monitornet.Parts.ITerminalSettingsHost;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import appeng.api.stacks.AEKey;

/**
 * Display settings of the wireless terminal, stored on the item itself.
 *
 * <p>Format is identical to the part ({@link TerminalSettingsNbt}), so settings can be copied
 * between the wired/wireless terminals.
 *
 * <p><b>1.20.1 → 1.21.1 changes</b>
 * <ul>
 *   <li>{@code ItemStack#getOrCreateTag()} was removed in 1.20.5+: item NBT is now a data
 *       component. The settings live in the vanilla {@code minecraft:custom_data} component and are
 *       read/written through {@link CustomData#update} / {@link CustomData#copyTag()}
 *       (same pattern AE2 19.2.17 itself uses, e.g. {@code appeng/debug/MeteoritePlacerItem.java:44,61}).</li>
 *   <li>{@code AEKey#fromTagGeneric}/{@code toTagGeneric} need a {@link HolderLookup.Provider}
 *       (evidence: {@code reference/AE2-1.21.1-19.2.17/appeng/api/stacks/AEKey.java:109,120}), so the
 *       registry lookup is passed into the constructor by the menu that owns the item host
 *       ({@code host.getPlayer().level().registryAccess()}).</li>
 * </ul>
 */
public final class WirelessTerminalSettings implements ITerminalSettingsHost {

    private final ItemStack stack;
    private final HolderLookup.Provider registries;

    /**
     * Reference-equality cache keyed by the immutable {@link CustomData} component on {@link #stack}.
     * Avoids cloning {@link CompoundTag} and re-parsing all overrides on every server tick.
     */
    private CustomData cachedSource;
    private TerminalSettings cachedGlobal = TerminalSettings.DEFAULT;
    private Map<AEKey, TerminalSettings> cachedOverrides = Map.of();
    private int cachedViewMode = TerminalSettings.VIEW_TEXT;
    private int cachedStyle = TerminalSettingsNbt.DEFAULT_STYLE;

    public WirelessTerminalSettings(ItemStack stack, HolderLookup.Provider registries) {
        this.stack = stack;
        this.registries = registries;
    }

    /** Reload cached fields only when the stack's immutable {@link CustomData} instance changed. */
    private void ensureLoaded() {
        CustomData current = this.stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (current == this.cachedSource) {
            return;
        }
        CompoundTag tag = current.copyTag();
        this.cachedGlobal = TerminalSettingsNbt.readGlobal(tag);
        this.cachedOverrides = TerminalSettingsNbt.readOverrides(tag, this.registries);
        this.cachedViewMode = TerminalSettingsNbt.readViewMode(tag);
        this.cachedStyle = TerminalSettingsNbt.readStyle(tag);
        this.cachedSource = current;
    }

    /** Read-modify-write the settings tag on the item stack and invalidate the memory cache. */
    private void updateTag(Consumer<CompoundTag> action) {
        CustomData.update(DataComponents.CUSTOM_DATA, this.stack, action);
        this.cachedSource = null;
    }

    @Override
    public TerminalSettings getGlobalSetting() {
        ensureLoaded();
        return this.cachedGlobal;
    }

    @Override
    public TerminalSettings getSetting(AEKey key) {
        ensureLoaded();
        return this.cachedOverrides.getOrDefault(key, this.cachedGlobal);
    }

    @Override
    public void setGlobalSetting(TerminalSettings setting) {
        updateTag(tag -> {
            TerminalSettingsNbt.writeGlobal(tag, setting);
            // Same as the wired version: the global button clears all per-row overrides.
            TerminalSettingsNbt.writeOverrides(tag, Map.of(), this.registries);
        });
    }

    @Override
    public void setRowSetting(AEKey key, TerminalSettings setting) {
        updateTag(tag -> {
            var overrides = new HashMap<>(TerminalSettingsNbt.readOverrides(tag, this.registries));
            overrides.put(key, setting);
            TerminalSettingsNbt.writeOverrides(tag, overrides, this.registries);
        });
    }

    @Override
    public void setGlobalRoutine(int routineOrdinal) {
        int clamped = Math.max(0, Math.min(TerminalSettings.routineCount() - 1, routineOrdinal));
        updateTag(tag -> {
            var global = TerminalSettingsNbt.readGlobal(tag).withRoutine(clamped);
            TerminalSettingsNbt.writeGlobal(tag, global);
            var overrides = new HashMap<>(TerminalSettingsNbt.readOverrides(tag, this.registries));
            if (!overrides.isEmpty()) {
                overrides.replaceAll((k, v) -> v.withRoutine(clamped));
                TerminalSettingsNbt.writeOverrides(tag, overrides, this.registries);
            }
        });
    }

    @Override
    public int getViewMode() {
        ensureLoaded();
        return this.cachedViewMode;
    }

    @Override
    public void setViewMode(int viewMode) {
        updateTag(tag -> TerminalSettingsNbt.writeViewMode(tag, viewMode));
    }

    @Override
    public int getTerminalStyle() {
        ensureLoaded();
        return this.cachedStyle;
    }

    @Override
    public void setTerminalStyle(int styleOrdinal) {
        updateTag(tag -> TerminalSettingsNbt.writeStyle(tag, Math.max(0, Math.min(3, styleOrdinal))));
    }
}
