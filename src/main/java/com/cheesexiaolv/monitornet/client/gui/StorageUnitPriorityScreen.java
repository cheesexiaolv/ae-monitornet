package com.cheesexiaolv.monitornet.client.gui;

import java.util.OptionalInt;

import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalMenu;
import com.cheesexiaolv.monitornet.network.StorageUnitSnapshot;

import net.minecraft.network.chat.Component;

import appeng.api.stacks.AEItemKey;
import appeng.client.gui.AESubScreen;
import appeng.client.gui.Icon;
import appeng.client.gui.NumberEntryType;
import appeng.client.gui.widgets.NumberEntryWidget;
import appeng.client.gui.widgets.TabButton;
import appeng.menu.SlotSemantics;

/**
 * 存储单元终端的内嵌优先级编辑子界面（复用 AE2 原生 {@code /screens/priority.json} 样式）。
 *
 * <p>无需在客户端加载远端存储单元方块，直接通过当前打开的终端菜单下发新优先级，跨维度/超视距及第三方
 * {@code IPriorityHost} 存储单元均可安全调整，并支持一键返回存储单元终端。
 */
public class StorageUnitPriorityScreen<C extends StorageUnitTerminalMenu>
        extends AESubScreen<C, StorageUnitTerminalScreen<C>> {

    private final int unitId;
    private final String unitTitle;
    private final NumberEntryWidget priorityInput;

    public StorageUnitPriorityScreen(StorageUnitTerminalScreen<C> parent, StorageUnitSnapshot.Unit unit) {
        super(parent, "/screens/priority.json");
        this.unitId = unit.unitId();
        this.unitTitle = unit.title();

        Component backLabel = Component.literal(unit.title());
        TabButton backButton;
        if (unit.icon() instanceof AEItemKey itemKey) {
            backButton = new TabButton(itemKey.toStack(), backLabel, btn -> this.returnToParent());
        } else {
            backButton = new TabButton(Icon.BACK, backLabel, btn -> this.returnToParent());
        }
        this.widgets.add("back", backButton);

        this.priorityInput = this.widgets.addNumberEntryWidget("priority", NumberEntryType.UNITLESS);
        this.priorityInput.setTextFieldStyle(this.getStyle().getWidget("priorityInput"));
        this.priorityInput.setMinValue(Integer.MIN_VALUE);
        this.priorityInput.setMaxValue(Integer.MAX_VALUE);
        this.priorityInput.setLongValue(unit.priority());
        this.priorityInput.setOnChange(this::savePriority);
        this.priorityInput.setOnConfirm(() -> {
            this.savePriority();
            this.returnToParent();
        });
    }

    @Override
    protected void init() {
        super.init();
        this.setSlotsHidden(SlotSemantics.TOOLBOX, true);
        this.setSlotsHidden(SlotSemantics.VIEW_CELL, true);
        this.setSlotsHidden(SlotSemantics.UPGRADE, true);
        this.setTextContent("dialog_title",
                Component.translatable("gui.ae_monitornet.unit_terminal.priority_title", this.unitTitle));
    }

    private void savePriority() {
        OptionalInt val = this.priorityInput.getIntValue();
        if (val.isPresent()) {
            this.getParent().sendSetUnitPriority(this.unitId, val.getAsInt());
        }
    }
}
