package com.cheesexiaolv.monitornet.client.gui;

import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalMenu;

import net.minecraft.network.chat.Component;

import appeng.client.gui.AESubScreen;
import appeng.client.gui.Icon;
import appeng.client.gui.widgets.AECheckbox;
import appeng.client.gui.widgets.TabButton;
import appeng.core.localization.GuiText;
import appeng.integration.abstraction.ItemListMod;
import appeng.menu.SlotSemantics;

/**
 * 存储单元终端的搜索设置子界面（对齐 AE2 {@code TerminalSettingsScreen} 的搜索框与 JEI/EMI/REI 联动项）。
 */
public class StorageUnitTerminalSettingsScreen<C extends StorageUnitTerminalMenu>
        extends AESubScreen<C, StorageUnitTerminalScreen<C>> {

    private final AECheckbox useInternalSearchRadio;
    private final AECheckbox useExternalSearchRadio;
    private final AECheckbox rememberCheckbox;
    private final AECheckbox autoFocusCheckbox;
    private final AECheckbox syncWithExternalCheckbox;
    private final AECheckbox clearExternalCheckbox;

    public StorageUnitTerminalSettingsScreen(StorageUnitTerminalScreen<C> parent) {
        super(parent, "/screens/storage_unit_terminal_settings.json");

        this.widgets.add("back", new TabButton(Icon.BACK, parent.getTitle(), btn -> this.returnToParent()));

        Component externalSearchMod;
        boolean hasExternalSearch;
        if (ItemListMod.isEnabled()) {
            externalSearchMod = Component.literal(ItemListMod.getShortName());
            hasExternalSearch = true;
        } else {
            externalSearchMod = Component.literal("JEI/EMI/REI");
            hasExternalSearch = false;
        }

        this.useInternalSearchRadio = this.widgets.addCheckbox(
                "useInternalSearchRadio", GuiText.SearchSettingsUseInternalSearch.text(), this::switchToAeSearch);
        this.useInternalSearchRadio.setRadio(true);

        this.useExternalSearchRadio = this.widgets.addCheckbox(
                "useExternalSearchRadio",
                GuiText.SearchSettingsUseExternalSearch.text(externalSearchMod),
                this::switchToExternalSearch);
        this.useExternalSearchRadio.setRadio(true);
        this.useExternalSearchRadio.active = hasExternalSearch;

        this.rememberCheckbox = this.widgets.addCheckbox(
                "rememberCheckbox", GuiText.SearchSettingsRememberSearch.text(), this::save);
        this.autoFocusCheckbox = this.widgets.addCheckbox(
                "autoFocusCheckbox", GuiText.SearchSettingsAutoFocus.text(), this::save);
        this.syncWithExternalCheckbox = this.widgets.addCheckbox(
                "syncWithExternalCheckbox",
                GuiText.SearchSettingsSyncWithExternal.text(externalSearchMod),
                this::save);
        this.clearExternalCheckbox = this.widgets.addCheckbox(
                "clearExternalCheckbox",
                GuiText.SearchSettingsClearExternal.text(externalSearchMod),
                this::save);

        updateState();
    }

    @Override
    protected void init() {
        super.init();
        this.setSlotsHidden(SlotSemantics.TOOLBOX, true);
        this.setSlotsHidden(SlotSemantics.VIEW_CELL, true);
        this.setSlotsHidden(SlotSemantics.UPGRADE, true);
    }

    private void switchToAeSearch() {
        this.useInternalSearchRadio.setSelected(true);
        this.useExternalSearchRadio.setSelected(false);
        save();
    }

    private void switchToExternalSearch() {
        this.useInternalSearchRadio.setSelected(false);
        this.useExternalSearchRadio.setSelected(true);
        save();
    }

    private void updateState() {
        this.useInternalSearchRadio.setSelected(!this.config.isUseExternalSearch());
        this.useExternalSearchRadio.setSelected(this.config.isUseExternalSearch());
        this.rememberCheckbox.setSelected(this.config.isRememberLastSearch());
        this.autoFocusCheckbox.setSelected(this.config.isAutoFocusSearch());
        this.syncWithExternalCheckbox.setSelected(this.config.isSyncWithExternalSearch());
        this.clearExternalCheckbox.setSelected(this.config.isClearExternalSearchOnOpen());

        boolean internal = this.useInternalSearchRadio.isSelected();
        this.rememberCheckbox.visible = internal;
        this.autoFocusCheckbox.visible = internal;
        this.syncWithExternalCheckbox.visible = internal;
        this.clearExternalCheckbox.visible = !internal;
    }

    private void save() {
        this.config.setUseExternalSearch(this.useExternalSearchRadio.isSelected());
        this.config.setRememberLastSearch(this.rememberCheckbox.isSelected());
        this.config.setAutoFocusSearch(this.autoFocusCheckbox.isSelected());
        this.config.setSyncWithExternalSearch(this.syncWithExternalCheckbox.isSelected());
        this.config.setClearExternalSearchOnOpen(this.clearExternalCheckbox.isSelected());
        updateState();
    }
}
