package com.cheesexiaolv.monitornet.Parts;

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

import appeng.api.parts.IPartItem;
import appeng.api.parts.IPartModel;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.PartModel;
import appeng.parts.reporting.AbstractDisplayPart;

/**
 * ME 存储单元终端（线缆面板部件）。
 *
 * <p>按网络中的存储挂载单元（驱动器、ME 箱子、存储总线、多方块存储等 {@code IStorageProvider}）
 * 分组展示存储内容，并支持与原版 ME 终端一致的直接存取物品与装卸流体容器操作。
 */
public class StorageUnitTerminalPart extends AbstractDisplayPart {

    private static final String KEY_STYLE = "ae_monitornetStyle";
    private static final String KEY_SORT = "ae_monitornetSort";

    public static final ResourceLocation MODEL_OFF =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "part/storage_unit_terminal_off");
    public static final ResourceLocation MODEL_ON =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "part/storage_unit_terminal_on");

    public static final IPartModel MODELS_OFF = new PartModel(MODEL_BASE, MODEL_OFF, MODEL_STATUS_OFF);
    public static final IPartModel MODELS_ON = new PartModel(MODEL_BASE, MODEL_ON, MODEL_STATUS_ON);
    public static final IPartModel MODELS_HAS_CHANNEL =
            new PartModel(MODEL_BASE, MODEL_ON, MODEL_STATUS_HAS_CHANNEL);

    private int terminalStyle = TerminalSettingsNbt.DEFAULT_STYLE;
    private int sortOrder = 0;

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

    public int getTerminalStyle() {
        return this.terminalStyle;
    }

    public void setTerminalStyle(int styleOrdinal) {
        this.terminalStyle = Math.max(0, Math.min(3, styleOrdinal));
        markDirty();
    }

    public int getSortOrder() {
        return this.sortOrder;
    }

    public void setSortOrder(int sortOrdinal) {
        this.sortOrder = Math.max(0, Math.min(2, sortOrdinal));
        markDirty();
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
    }
}
