package com.cheesexiaolv.monitornet.Parts;

import java.util.List;

import com.cheesexiaolv.monitornet.AeMonitorNet;
import com.cheesexiaolv.monitornet.Logic.TerminalSettingsNbt;
import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalMenu;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Settings;
import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.api.config.ViewItems;
import appeng.api.implementations.blockentities.IViewCellStorage;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.parts.IPartItem;
import appeng.api.parts.IPartModel;
import appeng.api.storage.ILinkStatus;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.MEStorage;
import appeng.api.storage.SupplierStorage;
import appeng.api.util.IConfigManager;
import appeng.api.util.KeyTypeSelection;
import appeng.api.util.KeyTypeSelectionHost;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.PartModel;
import appeng.parts.reporting.AbstractDisplayPart;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;

/**
 * ME 存储单元终端（线缆面板部件）。
 *
 * <p>按网络中的存储挂载单元（驱动器、ME 箱子、存储总线、多方块存储等 {@code IStorageProvider}）
 * 分组展示存储内容，支持定向存取、5 格视角元件过滤及远程配置/优先级调整。
 */
public class StorageUnitTerminalPart extends AbstractDisplayPart
        implements IStorageUnitTerminalHost, ITerminalHost, IViewCellStorage, InternalInventoryHost,
                KeyTypeSelectionHost {

    private static final String KEY_STYLE = "ae_monitornetStyle";
    private static final String KEY_SORT = "ae_monitornetSort";
    private static final String KEY_SORT_DIR = "ae_monitornetSortDir";
    private static final String KEY_UNIT_SORT = "ae_monitornetUnitSort";
    private static final String KEY_VIEW_CELL = "viewCell";

    public static final ResourceLocation MODEL_OFF =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "part/storage_unit_terminal_off");
    public static final ResourceLocation MODEL_ON =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "part/storage_unit_terminal_on");

    public static final IPartModel MODELS_OFF = new PartModel(MODEL_BASE, MODEL_OFF, MODEL_STATUS_OFF);
    public static final IPartModel MODELS_ON = new PartModel(MODEL_BASE, MODEL_ON, MODEL_STATUS_ON);
    public static final IPartModel MODELS_HAS_CHANNEL =
            new PartModel(MODEL_BASE, MODEL_ON, MODEL_STATUS_HAS_CHANNEL);

    private final AppEngInternalInventory viewCells = new AppEngInternalInventory(this, 5);
    private final IConfigManager terminalConfig = IConfigManager.builder(this::markDirty)
            .registerSetting(Settings.SORT_BY, SortOrder.AMOUNT)
            .registerSetting(Settings.VIEW_MODE, ViewItems.STORED)
            .registerSetting(Settings.SORT_DIRECTION, SortDir.ASCENDING)
            .build();
    private final KeyTypeSelection keyTypeSelection = new KeyTypeSelection(this::markDirty, keyType -> true);
    private int terminalStyle = TerminalSettingsNbt.DEFAULT_STYLE;
    private int sortOrder = 0;
    private int sortDir = 0;
    private int unitSortOrder = 0;

    public StorageUnitTerminalPart(IPartItem<?> partItem) {
        super(partItem, true);
    }

    @Override
    public boolean onUseItemOn(ItemStack heldItem, Player player, InteractionHand hand, Vec3 pos) {
        if (super.onUseItemOn(heldItem, player, hand, pos)) {
            return true;
        }
        return openTerminal(player);
    }

    @Override
    public boolean onUseWithoutItem(Player player, Vec3 pos) {
        return openTerminal(player);
    }

    private boolean openTerminal(Player player) {
        if (!isClientSide()) {
            MenuOpener.open(StorageUnitTerminalMenu.TYPE, player, MenuLocators.forPart(this));
        }
        return true;
    }

    @Override
    public IPartModel getStaticModels() {
        return this.selectModel(MODELS_OFF, MODELS_ON, MODELS_HAS_CHANNEL);
    }

    @Override
    public void addAdditionalDrops(List<ItemStack> drops, boolean wrenched) {
        super.addAdditionalDrops(drops, wrenched);
        for (ItemStack stack : this.viewCells) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        this.viewCells.clear();
    }

    @Override
    public InternalInventory getViewCellStorage() {
        return this.viewCells;
    }

    @Override
    public IConfigManager getConfigManager() {
        return this.terminalConfig;
    }

    @Override
    public MEStorage getInventory() {
        return new SupplierStorage(() -> {
            IGrid grid = this.getMainNode().getGrid();
            return grid != null ? grid.getStorageService().getInventory() : null;
        });
    }

    @Override
    public ILinkStatus getLinkStatus() {
        return ILinkStatus.ofManagedNode(this.getMainNode());
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        MenuOpener.returnTo(StorageUnitTerminalMenu.TYPE, player, subMenu.getLocator());
    }

    @Override
    public ItemStack getMainMenuIcon() {
        return new ItemStack(this.getPartItem());
    }

    @Override
    public void saveChangedInventory(AppEngInternalInventory inv) {
        if (getHost() != null) {
            getHost().markForSave();
        }
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        if (getHost() != null) {
            getHost().markForSave();
        }
    }

    @Override
    public int getTerminalStyle() {
        return this.terminalStyle;
    }

    @Override
    public void setTerminalStyle(int styleOrdinal) {
        this.terminalStyle = Math.max(0, Math.min(3, styleOrdinal));
        markDirty();
    }

    @Override
    public int getSortOrder() {
        return this.sortOrder;
    }

    @Override
    public void setSortOrder(int sortOrdinal) {
        this.sortOrder = Math.max(0, Math.min(2, sortOrdinal));
        markDirty();
    }

    @Override
    public int getSortDir() {
        return this.sortDir;
    }

    @Override
    public void setSortDir(int sortDirOrdinal) {
        this.sortDir = sortDirOrdinal == 1 ? 1 : 0;
        markDirty();
    }

    @Override
    public int getUnitSortOrder() {
        return this.unitSortOrder;
    }

    @Override
    public void setUnitSortOrder(int unitSortOrdinal) {
        this.unitSortOrder = Math.max(0, Math.min(4, unitSortOrdinal));
        markDirty();
    }

    @Override
    public KeyTypeSelection getKeyTypeSelection() {
        return this.keyTypeSelection;
    }

    private void markDirty() {
        if (getHost() != null) {
            getHost().markForSave();
            getHost().markForUpdate();
        }
    }

    @Override
    public void writeToNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.writeToNBT(data, registries);
        data.putInt(KEY_STYLE, this.terminalStyle);
        data.putInt(KEY_SORT, this.sortOrder);
        data.putInt(KEY_SORT_DIR, this.sortDir);
        data.putInt(KEY_UNIT_SORT, this.unitSortOrder);
        this.keyTypeSelection.writeToNBT(data);
        this.viewCells.writeToNBT(data, KEY_VIEW_CELL, registries);
    }

    @Override
    public void readFromNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.readFromNBT(data, registries);
        if (data.contains(KEY_STYLE)) {
            this.terminalStyle = Math.max(0, Math.min(3, data.getInt(KEY_STYLE)));
        }
        if (data.contains(KEY_SORT)) {
            this.sortOrder = Math.max(0, Math.min(2, data.getInt(KEY_SORT)));
        }
        if (data.contains(KEY_SORT_DIR)) {
            this.sortDir = data.getInt(KEY_SORT_DIR) == 1 ? 1 : 0;
        }
        if (data.contains(KEY_UNIT_SORT)) {
            this.unitSortOrder = Math.max(0, Math.min(4, data.getInt(KEY_UNIT_SORT)));
        }
        if (data.contains("enabledKeyTypes")) {
            this.keyTypeSelection.readFromNBT(data, registries);
        }
        this.viewCells.readFromNBT(data, KEY_VIEW_CELL, registries);
    }
}
