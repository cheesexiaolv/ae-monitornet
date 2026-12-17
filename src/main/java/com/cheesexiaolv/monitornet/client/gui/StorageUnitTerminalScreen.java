package com.cheesexiaolv.monitornet.client.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.AeMonitorNet;
import com.cheesexiaolv.monitornet.menu.StorageUnitTerminalMenu;
import com.cheesexiaolv.monitornet.network.MonitorNetNetwork;
import com.cheesexiaolv.monitornet.network.StorageUnitActionPacket;
import com.cheesexiaolv.monitornet.network.StorageUnitSnapshot;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.behaviors.EmptyingAction;
import appeng.api.client.AEKeyRendering;
import appeng.api.config.ActionItems;
import appeng.api.config.Settings;
import appeng.api.config.SortDir;
import appeng.api.config.SortOrder;
import appeng.api.config.TerminalStyle;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.AmountFormat;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.AEKeyFilter;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.AESubScreen;
import appeng.client.gui.Icon;
import appeng.client.gui.StackWithBounds;
import appeng.client.gui.implementations.KeyTypeSelectionScreen;
import appeng.client.gui.me.common.StackSizeRenderer;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.client.gui.widgets.ActionButton;
import appeng.client.gui.widgets.IconButton;
import appeng.client.gui.widgets.KeyTypeSelectionButton;
import appeng.client.gui.widgets.Scrollbar;
import appeng.client.gui.widgets.SettingToggleButton;
import appeng.client.gui.widgets.TabButton;
import appeng.client.gui.widgets.ToolboxPanel;
import appeng.client.gui.widgets.UpgradesPanel;
import appeng.core.AEConfig;
import appeng.core.localization.ButtonToolTips;
import appeng.core.localization.GuiText;
import appeng.core.localization.Tooltips;
import appeng.core.network.serverbound.SwitchGuisPacket;
import appeng.integration.abstraction.ItemListMod;
import appeng.items.storage.ViewCellItem;
import appeng.menu.SlotSemantics;
import appeng.menu.me.crafting.CraftingStatusMenu;
import appeng.util.prioritylist.IPartitionList;

/**
 * ME 存储单元终端（有线与无线共用）的客户端界面。
 */
public class StorageUnitTerminalScreen<C extends StorageUnitTerminalMenu> extends AEBaseScreen<C> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "textures/gui/storage_unit_terminal.png");
    private static final ResourceLocation TOGGLE_ICON_SHEET =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "textures/gui/unit_terminal_icons.png");
    private static final int TEX_SIZE = 256;
    private static final int TOGGLE_ICON_SHEET_SIZE = 16;

    // ---- 与 AE2 PatternAccessTermScreen 一致的面板切块几何 ----
    private static final int GUI_WIDTH = 195;
    private static final int HEADER_H = 17;
    private static final int FOOTER_H = 99;
    private static final int ROW_H = 18;
    private static final int COLUMNS = 9;
    private static final int LIST_LEFT = 7;
    private static final int LIST_RIGHT = 169;
    private static final int SLOT_LEFT = 8;

    private static final int V_HEADER = 0;
    private static final int V_TEXT_TOP = 17;
    private static final int V_TEXT_MID = 53;
    private static final int V_TEXT_BOT = 89;
    private static final int V_INV_TOP = 35;
    private static final int V_INV_MID = 71;
    private static final int V_INV_BOT = 107;
    private static final int V_FOOTER = 125;

    // ---- 分组标题行内按钮（14×14 复用 WidgetSprites）与状态条坐标（面板相对）----
    private static final int BTN_SIZE = WidgetSprites.SHORT_W;
    private static final int TOGGLE_BTN_LEFT = 8;
    private static final int LOCATE_BTN_LEFT = 155;
    private static final int LOCATE_BTN_RIGHT = LOCATE_BTN_LEFT + BTN_SIZE;
    private static final int CONFIG_BTN_LEFT = 140;
    private static final int BAR_WIDTH = 30;
    private static final int BAR_INNER_W = 28;
    private static final int UNIT_SORT_MODES = 5;

    private static final int COL_HEADER_HOVER = 0x24FFFFFF;
    private static final int COL_SLOT_HOVER = 0x80FFFFFF;
    private static final int COL_BAR_BORDER = 0xFF3A3A3A;
    private static final int COL_BAR_BG = 0xFF1E1E1E;
    private static final int COL_BAR_OK = 0xFF3CB371;
    private static final int COL_BAR_WARN = 0xFFE69138;
    private static final int COL_BAR_FULL = 0xFFD94848;
    private static final int COL_COUNT_DIM = 0xFF666666;
    private static final int COL_OFFLINE_BG = 0x60000000;
    private static final int COL_OFFLINE_TEXT = 0xFFFF6B6B;

    private static String rememberedSearch = "";

    private final Scrollbar scrollbar;
    private final AETextField searchField;
    private final TabButton craftingStatusBtn;
    private final SettingToggleButton<SortOrder> sortButton;
    private final SettingToggleButton<SortDir> sortDirButton;
    private final SettingToggleButton<TerminalStyle> styleButton;
    private final UnitSortButton unitSortButton;
    private final CollapseAllButton collapseAllButton;
    private final boolean supportsViewCells;

    private final List<Row> rows = new ArrayList<>();
    private final Map<AEKey, String> lowerNameCache = new HashMap<>();
    private final Set<Integer> searchCollapsedIds = new HashSet<>();
    private final List<ItemStack> currentViewCells = new ArrayList<>();
    @Nullable
    private IPartitionList viewCellFilter;

    private String activeSearchQuery = "";
    private int visibleRows = 4;
    private int styleOverride = -1;
    private int sortOverride = -1;
    private int sortDirOverride = -1;
    private int unitSortOverride = -1;
    private int lastRevision = -1;
    private int lastSyncedStyle = -1;
    private int lastSyncedSort = -1;
    private int lastSyncedSortDir = -1;
    private int lastSyncedUnitSort = -1;
    private Map<AEKeyType, Boolean> lastSyncedKeyTypes = Map.of();
    private boolean lastSearchActive;
    private int expandedUnitCount;
    private int soleExpandedUnitId;
    private int pressedUnitId = -1;
    private int pressedBtn;

    public StorageUnitTerminalScreen(C menu, Inventory playerInventory, Component title, ScreenStyle style) {
        super(menu, playerInventory, title, style);
        this.imageWidth = GUI_WIDTH;

        this.scrollbar = this.widgets.addScrollBar("scrollbar", Scrollbar.BIG);
        this.searchField = this.widgets.addTextField("search");
        this.searchField.setPlaceholder(GuiText.SearchPlaceholder.text());
        this.searchField.setResponder(this::onInternalSearchChanged);

        // 右上角合成状态按钮（与 AE2 ME 终端一致，支持跳转合成监控并显示进行中的任务数）
        this.craftingStatusBtn = new TabButton(
                Icon.CRAFT_HAMMER,
                GuiText.CraftingStatus.text(),
                btn -> PacketDistributor.sendToServer(SwitchGuisPacket.openSubMenu(CraftingStatusMenu.TYPE)));
        this.widgets.add("craftingStatus", this.craftingStatusBtn);

        // 右侧视角元件面板（有线版 5 格）与网络工具箱面板（背包携带网络工具时显示）
        List<Slot> viewCellSlots = menu.getSlots(SlotSemantics.VIEW_CELL);
        this.supportsViewCells = !viewCellSlots.isEmpty();
        if (this.supportsViewCells) {
            List<Component> tooltip = Collections.singletonList(GuiText.TerminalViewCellsTooltip.text());
            this.widgets.add("viewCells", new UpgradesPanel(viewCellSlots, () -> tooltip));
        }
        if (menu.getToolbox().isPresent()) {
            this.widgets.add("toolbox", new ToolboxPanel(style, menu.getToolbox().getName()));
        }

        // 左侧工具栏：完整对齐 ME 终端（排序依据 / 排序方向 / AE2 原生可见类型子窗口 / 终端设置 / 终端风格 / 存储单元排序 / 全部折叠）
        this.sortButton = this.addToLeftToolbar(new SettingToggleButton<>(
                Settings.SORT_BY,
                currentSortBy(),
                order -> order == SortOrder.AMOUNT || order == SortOrder.NAME || order == SortOrder.MOD,
                this::toggleSortOrder));
        this.sortDirButton = this.addToLeftToolbar(new SettingToggleButton<>(
                Settings.SORT_DIRECTION,
                currentSortDir(),
                this::toggleSortDir));
        if (AEKeyTypes.getAll().size() > 1 && menu.getSubMenuHost() != null) {
            this.addToLeftToolbar(KeyTypeSelectionButton.create(
                    this, menu.getSubMenuHost(), GuiText.ConfigureVisibleTypes.text()));
        }
        this.addToLeftToolbar(new ActionButton(ActionItems.TERMINAL_SETTINGS, this::showSettings));
        this.styleButton = this.addToLeftToolbar(new SettingToggleButton<>(
                Settings.TERMINAL_STYLE, currentStyle(), this::toggleTerminalStyle));
        this.unitSortButton = this.addToLeftToolbar(new UnitSortButton());
        this.collapseAllButton = this.addToLeftToolbar(new CollapseAllButton());

        if ((menu.isReturnedFromSubScreen() || this.config.isRememberLastSearch())
                && rememberedSearch != null && !rememberedSearch.isEmpty()) {
            this.searchField.setValue(rememberedSearch);
            this.searchField.selectAll();
            setActiveSearchText(rememberedSearch);
        }
        if (!menu.isReturnedFromSubScreen()
                && this.config.isUseExternalSearch()
                && this.config.isClearExternalSearchOnOpen()) {
            ItemListMod.setSearchText("");
        }
    }

    @Override
    protected void init() {
        this.visibleRows = computeVisibleRows();
        this.imageHeight = HEADER_H + FOOTER_H + this.visibleRows * ROW_H;

        super.init();

        if (shouldAutoFocus()) {
            this.setInitialFocus(this.searchField);
        }
        resetScrollbar();
    }

    private int computeVisibleRows() {
        int maxRows = Math.max(2, (this.height - HEADER_H - FOOTER_H - 54) / ROW_H);
        return Math.max(2, Math.min(maxRows, currentStyle().getRows(maxRows)));
    }

    private boolean shouldAutoFocus() {
        return this.config.isAutoFocusSearch() && !this.config.isUseExternalSearch();
    }

    private void showSettings() {
        this.switchToScreen(new StorageUnitTerminalSettingsScreen<>(this));
    }

    @Override
    protected <P extends AEBaseScreen<C>> void onReturnFromSubScreen(AESubScreen<C, P> subScreen) {
        if (subScreen instanceof StorageUnitTerminalSettingsScreen<?>) {
            reinitialize();
            if (!this.config.isUseExternalSearch()) {
                setActiveSearchText(this.searchField.getValue());
            }
        } else if (subScreen instanceof KeyTypeSelectionScreen<?, ?>) {
            rebuildRows();
        }
    }

    @Override
    public void removed() {
        super.removed();
        storeSearchState();
    }

    public void storeSearchState() {
        rememberedSearch = this.searchField.getValue();
    }

    // ------------------------------------------------------------------
    // 设置与工具栏回调
    // ------------------------------------------------------------------

    private TerminalStyle currentStyle() {
        int ordinal = this.styleOverride >= 0 ? this.styleOverride : this.menu.terminalStyle;
        TerminalStyle[] values = TerminalStyle.values();
        return values[Math.max(0, Math.min(values.length - 1, ordinal))];
    }

    private SortOrder currentSortBy() {
        int ordinal = this.sortOverride >= 0 ? this.sortOverride : this.menu.sortOrder;
        return switch (ordinal) {
            case 1 -> SortOrder.NAME;
            case 2 -> SortOrder.MOD;
            default -> SortOrder.AMOUNT;
        };
    }

    private SortDir currentSortDir() {
        int ordinal = this.sortDirOverride >= 0 ? this.sortDirOverride : this.menu.sortDir;
        return ordinal == 1 ? SortDir.DESCENDING : SortDir.ASCENDING;
    }

    private int currentUnitSortOrder() {
        int raw = this.unitSortOverride >= 0 ? this.unitSortOverride : this.menu.unitSortOrder;
        return Math.max(0, Math.min(UNIT_SORT_MODES - 1, raw));
    }

    private static int sortOrderToOrdinal(SortOrder order) {
        return switch (order) {
            case NAME -> 1;
            case MOD -> 2;
            default -> 0;
        };
    }

    private void toggleTerminalStyle(SettingToggleButton<TerminalStyle> button, boolean backwards) {
        TerminalStyle next = button.getNextValue(backwards);
        button.set(next);
        this.styleOverride = next.ordinal();
        this.menu.sendSetTerminalStyle(next.ordinal());
        reinitialize();
    }

    private void toggleSortOrder(SettingToggleButton<SortOrder> button, boolean backwards) {
        SortOrder next = button.getNextValue(backwards);
        button.set(next);
        int ord = sortOrderToOrdinal(next);
        this.sortOverride = ord;
        this.menu.sendSetSortOrder(ord);
        rebuildRows();
    }

    private void toggleSortDir(SettingToggleButton<SortDir> button, boolean backwards) {
        SortDir next = button.getNextValue(backwards);
        button.set(next);
        int ord = next == SortDir.DESCENDING ? 1 : 0;
        this.sortDirOverride = ord;
        this.menu.sendSetSortDir(ord);
        rebuildRows();
    }

    private void cycleUnitSort(boolean backwards) {
        int cur = currentUnitSortOrder();
        int next = backwards
                ? (cur - 1 + UNIT_SORT_MODES) % UNIT_SORT_MODES
                : (cur + 1) % UNIT_SORT_MODES;
        this.unitSortOverride = next;
        this.menu.sendSetUnitSortOrder(next);
        rebuildRows();
    }

    private void onInternalSearchChanged(String raw) {
        if (!this.config.isUseExternalSearch()) {
            setActiveSearchText(raw);
        }
    }

    private void setActiveSearchText(@Nullable String raw) {
        String normalized = raw == null ? "" : raw;
        boolean changed = !Objects.equals(this.activeSearchQuery, normalized);
        this.activeSearchQuery = normalized;

        boolean active = !normalized.isBlank();
        if (!active) {
            this.searchCollapsedIds.clear();
        }
        if (active != this.lastSearchActive) {
            this.lastSearchActive = active;
            sendUnitAction(active ? 1 : 0, StorageUnitActionPacket.ACTION_SET_SEARCH_ACTIVE, 0, null);
        }
        if (changed) {
            rebuildRows();
        }
    }

    private void updateSearchSync() {
        if (this.config.isUseExternalSearch()) {
            this.searchField.setVisible(false);
            String ext = ItemListMod.getSearchText();
            if (!Objects.equals(this.activeSearchQuery, ext)) {
                setActiveSearchText(ext);
            }
        } else {
            this.searchField.setVisible(true);
            this.searchField.setTooltipMessage(List.of(
                    GuiText.SearchTooltip.text(),
                    GuiText.SearchTooltipModId.text(),
                    GuiText.SearchTooltipItemId.text()));
            if (this.config.isSyncWithExternalSearch()) {
                if (this.searchField.isFocused()) {
                    ItemListMod.setSearchText(this.searchField.getValue());
                } else if (ItemListMod.hasSearchFocus()) {
                    String ext = ItemListMod.getSearchText();
                    if (!Objects.equals(ext, this.searchField.getValue())) {
                        this.searchField.setValue(ext);
                    }
                }
            }
        }
    }

    private void reinitialize() {
        storeSearchState();
        new ArrayList<>(this.children()).forEach(this::removeWidget);
        this.init();
    }

    private void resetScrollbar() {
        this.scrollbar.setHeight(this.visibleRows * ROW_H - 2);
        this.scrollbar.setRange(0, Math.max(0, this.rows.size() - this.visibleRows), 2);
    }

    // ------------------------------------------------------------------
    // 行模型重建（视角元件 / 类型筛选 / 搜索 / 排序 / 切片）
    // ------------------------------------------------------------------

    private void rebuildRows() {
        this.rows.clear();
        this.expandedUnitCount = 0;
        this.soleExpandedUnitId = 0;
        List<StorageUnitSnapshot.Unit> units = this.menu.getClientUnits();
        if (units.isEmpty()) {
            resetScrollbar();
            return;
        }

        String query = this.activeSearchQuery.trim().toLowerCase(Locale.ROOT);
        boolean searching = !query.isEmpty();
        boolean modSearch = searching && query.startsWith("@") && query.length() > 1;
        String modQuery = modSearch ? query.substring(1) : "";
        Map<AEKeyType, Boolean> keyTypeMap = this.menu.getClientKeyTypeSelection().keyTypes();
        boolean hasTypeFilter = !keyTypeMap.isEmpty() && keyTypeMap.values().contains(Boolean.FALSE);
        IPartitionList partitionFilter = this.viewCellFilter;
        Comparator<StorageUnitSnapshot.Entry> comparator = entryComparator(currentSortBy(), currentSortDir());

        List<StorageUnitSnapshot.Unit> sortedUnits = new ArrayList<>(units);
        sortedUnits.sort(unitComparator(currentUnitSortOrder()));

        for (StorageUnitSnapshot.Unit unit : sortedUnits) {
            boolean unitCollapsed = searching
                    ? this.searchCollapsedIds.contains(unit.unitId())
                    : unit.collapsed();

            if (!searching && unitCollapsed) {
                this.rows.add(new HeaderRow(unit, unit.totalTypes(), true));
                continue;
            }

            boolean titleMatches = searching && !modSearch && unit.title().toLowerCase(Locale.ROOT).contains(query);
            List<StorageUnitSnapshot.Entry> filtered = new ArrayList<>();
            List<StorageUnitSnapshot.Entry> partitionMatched = new ArrayList<>();
            for (StorageUnitSnapshot.Entry entry : unit.entries()) {
                AEKey key = entry.key();
                if (hasTypeFilter && !Boolean.TRUE.equals(keyTypeMap.get(key.getType()))) {
                    continue;
                }
                if (partitionFilter != null && !partitionFilter.isListed(key)) {
                    continue;
                }
                partitionMatched.add(entry);
                if (!searching || matchesSearch(key, query, modSearch, modQuery)) {
                    filtered.add(entry);
                }
            }

            if (searching) {
                if (!titleMatches && filtered.isEmpty()) {
                    continue;
                }
                if (titleMatches && filtered.isEmpty() && !partitionMatched.isEmpty()) {
                    filtered.addAll(partitionMatched);
                }
            }

            int displayTypes = (searching || hasTypeFilter || partitionFilter != null)
                    ? filtered.size()
                    : unit.totalTypes();
            this.rows.add(new HeaderRow(unit, displayTypes, unitCollapsed));

            if (!unitCollapsed) {
                this.expandedUnitCount++;
                this.soleExpandedUnitId = this.expandedUnitCount == 1 ? unit.unitId() : 0;

                if (filtered.isEmpty()) {
                    // 空存储单元展开时仍显示一整行 9 个空格子，方便直接存入物品
                    this.rows.add(new SlotsRow(unit.unitId(), List.of(), 0, 0));
                } else {
                    filtered.sort(comparator);
                    for (int offset = 0; offset < filtered.size(); offset += COLUMNS) {
                        int count = Math.min(COLUMNS, filtered.size() - offset);
                        this.rows.add(new SlotsRow(unit.unitId(), filtered, offset, count));
                    }
                }
            }
        }

        resetScrollbar();
    }

    private boolean matchesSearch(AEKey key, String query, boolean modSearch, String modQuery) {
        if (modSearch) {
            return key.getModId().toLowerCase(Locale.ROOT).contains(modQuery);
        }
        return lowerName(key).contains(query)
                || key.getModId().toLowerCase(Locale.ROOT).contains(query)
                || key.getId().getPath().toLowerCase(Locale.ROOT).contains(query);
    }

    private String lowerName(AEKey key) {
        return this.lowerNameCache.computeIfAbsent(key,
                k -> k.getDisplayName().getString().toLowerCase(Locale.ROOT));
    }

    private Comparator<StorageUnitSnapshot.Entry> entryComparator(SortOrder sort, SortDir dir) {
        Comparator<StorageUnitSnapshot.Entry> base = switch (sort) {
            case NAME -> (a, b) -> {
                int cmp = lowerName(a.key()).compareTo(lowerName(b.key()));
                return cmp != 0 ? cmp : Long.compare(b.amount(), a.amount());
            };
            case MOD -> (a, b) -> {
                int cmp = a.key().getModId().compareToIgnoreCase(b.key().getModId());
                if (cmp != 0) {
                    return cmp;
                }
                cmp = lowerName(a.key()).compareTo(lowerName(b.key()));
                return cmp != 0 ? cmp : Long.compare(b.amount(), a.amount());
            };
            default -> (a, b) -> {
                int cmp = Long.compare(b.amount(), a.amount());
                return cmp != 0 ? cmp : lowerName(a.key()).compareTo(lowerName(b.key()));
            };
        };
        return dir == SortDir.DESCENDING ? base.reversed() : base;
    }

    private static Comparator<StorageUnitSnapshot.Unit> unitComparator(int mode) {
        return switch (mode) {
            case 1 -> Comparator
                    .comparingInt(StorageUnitSnapshot.Unit::priority)
                    .thenComparing(StorageUnitSnapshot.Unit::title, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(StorageUnitSnapshot.Unit::dimension)
                    .thenComparingInt(u -> u.pos().getX())
                    .thenComparingInt(u -> u.pos().getY())
                    .thenComparingInt(u -> u.pos().getZ());
            case 2 -> Comparator
                    .comparing(StorageUnitSnapshot.Unit::title, String.CASE_INSENSITIVE_ORDER)
                    .thenComparingInt((StorageUnitSnapshot.Unit u) -> -u.priority())
                    .thenComparing(StorageUnitSnapshot.Unit::dimension)
                    .thenComparingInt(u -> u.pos().getX())
                    .thenComparingInt(u -> u.pos().getY())
                    .thenComparingInt(u -> u.pos().getZ());
            case 3 -> Comparator
                    .comparingInt((StorageUnitSnapshot.Unit u) -> -u.totalTypes())
                    .thenComparingInt((StorageUnitSnapshot.Unit u) -> -u.priority())
                    .thenComparing(StorageUnitSnapshot.Unit::title, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(StorageUnitSnapshot.Unit::dimension)
                    .thenComparingInt(u -> u.pos().getX())
                    .thenComparingInt(u -> u.pos().getY())
                    .thenComparingInt(u -> u.pos().getZ());
            case 4 -> Comparator
                    .comparingDouble((StorageUnitSnapshot.Unit u) -> u.totalSlots() > 0
                            ? -((double) u.usedSlots() / u.totalSlots())
                            : 1.0)
                    .thenComparingInt((StorageUnitSnapshot.Unit u) -> -u.fullnessState())
                    .thenComparingInt((StorageUnitSnapshot.Unit u) -> -u.totalTypes())
                    .thenComparingInt((StorageUnitSnapshot.Unit u) -> -u.priority())
                    .thenComparing(StorageUnitSnapshot.Unit::title, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator
                    .comparingInt((StorageUnitSnapshot.Unit u) -> -u.priority())
                    .thenComparing(StorageUnitSnapshot.Unit::title, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(StorageUnitSnapshot.Unit::dimension)
                    .thenComparingInt(u -> u.pos().getX())
                    .thenComparingInt(u -> u.pos().getY())
                    .thenComparingInt(u -> u.pos().getZ());
        };
    }

    private boolean isAllCollapsed() {
        List<StorageUnitSnapshot.Unit> units = this.menu.getClientUnits();
        if (units.isEmpty()) {
            return false;
        }
        for (StorageUnitSnapshot.Unit unit : units) {
            if (!unit.collapsed()) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------
    // 每帧同步与客户端 tick
    // ------------------------------------------------------------------

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.supportsViewCells) {
            List<ItemStack> viewCells = this.menu.getViewCells();
            if (!this.currentViewCells.equals(viewCells)) {
                this.currentViewCells.clear();
                for (ItemStack stack : viewCells) {
                    this.currentViewCells.add(stack.copy());
                }
                this.viewCellFilter = ViewCellItem.createFilter(AEKeyFilter.none(), this.currentViewCells);
                rebuildRows();
            }
        }
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        updateSearchSync();

        boolean needRebuild = false;
        int rev = this.menu.getClientRevision();
        if (rev != this.lastRevision) {
            this.lastRevision = rev;
            needRebuild = true;
        }
        if (this.menu.sortOrder != this.lastSyncedSort) {
            this.lastSyncedSort = this.menu.sortOrder;
            if (this.sortOverride < 0 || this.sortOverride == this.menu.sortOrder) {
                this.sortOverride = -1;
                this.sortButton.set(currentSortBy());
                needRebuild = true;
            }
        }
        if (this.menu.sortDir != this.lastSyncedSortDir) {
            this.lastSyncedSortDir = this.menu.sortDir;
            if (this.sortDirOverride < 0 || this.sortDirOverride == this.menu.sortDir) {
                this.sortDirOverride = -1;
                this.sortDirButton.set(currentSortDir());
                needRebuild = true;
            }
        }
        if (this.menu.unitSortOrder != this.lastSyncedUnitSort) {
            this.lastSyncedUnitSort = this.menu.unitSortOrder;
            if (this.unitSortOverride < 0 || this.unitSortOverride == this.menu.unitSortOrder) {
                this.unitSortOverride = -1;
                needRebuild = true;
            }
        }
        Map<AEKeyType, Boolean> syncedKeyTypes = this.menu.getClientKeyTypeSelection().keyTypes();
        if (!syncedKeyTypes.equals(this.lastSyncedKeyTypes)) {
            this.lastSyncedKeyTypes = new HashMap<>(syncedKeyTypes);
            needRebuild = true;
        }
        if (this.menu.terminalStyle != this.lastSyncedStyle) {
            this.lastSyncedStyle = this.menu.terminalStyle;
            if (this.styleOverride < 0 || this.styleOverride == this.menu.terminalStyle) {
                this.styleOverride = -1;
                this.styleButton.set(currentStyle());
                if (computeVisibleRows() != this.visibleRows) {
                    reinitialize();
                    return;
                }
            }
        }
        if (this.styleOverride >= 0 && this.styleOverride == this.menu.terminalStyle) {
            this.styleOverride = -1;
            this.styleButton.set(currentStyle());
        }
        if (needRebuild) {
            rebuildRows();
        }
    }

    // ------------------------------------------------------------------
    // JEI / EMI / REI 等第三方配方模组悬停物品识别钩子
    // ------------------------------------------------------------------

    @Nullable
    @Override
    public StackWithBounds getStackUnderMouse(double mouseX, double mouseY) {
        StackWithBounds base = super.getStackUnderMouse(mouseX, mouseY);
        if (base != null) {
            return base;
        }
        int mx = (int) mouseX - this.leftPos;
        int my = (int) mouseY - this.topPos;
        if (!isInsideList(mx, my)) {
            return null;
        }
        int visualRow = (my - HEADER_H) / ROW_H;
        Row row = rowAt(my);
        if (!(row instanceof SlotsRow slotsRow)) {
            return null;
        }
        StorageUnitSnapshot.Entry entry = entryAt(slotsRow, mx, my);
        if (entry == null) {
            return null;
        }
        int col = (mx - SLOT_LEFT) / ROW_H;
        int sx = this.leftPos + SLOT_LEFT + col * ROW_H;
        int sy = this.topPos + (visualRow + 1) * ROW_H;
        return new StackWithBounds(
                new GenericStack(entry.key(), Math.max(1L, entry.amount())),
                new Rect2i(sx, sy, 16, 16));
    }

    // ------------------------------------------------------------------
    // 背景绘制（绝对坐标）
    // ------------------------------------------------------------------

    @Override
    public void drawBG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY,
            float partialTicks) {
        guiGraphics.blit(TEXTURE, offsetX, offsetY, 0, V_HEADER, GUI_WIDTH, HEADER_H, TEX_SIZE, TEX_SIZE);

        int scrollLevel = this.scrollbar.getCurrentScroll();
        int currentY = offsetY + HEADER_H;
        guiGraphics.blit(TEXTURE, offsetX, currentY + this.visibleRows * ROW_H,
                0, V_FOOTER, GUI_WIDTH, FOOTER_H, TEX_SIZE, TEX_SIZE);

        for (int i = 0; i < this.visibleRows; i++) {
            boolean first = i == 0;
            boolean last = i == this.visibleRows - 1;
            int textV = first ? V_TEXT_TOP : (last ? V_TEXT_BOT : V_TEXT_MID);
            guiGraphics.blit(TEXTURE, offsetX, currentY, 0, textV, GUI_WIDTH, ROW_H, TEX_SIZE, TEX_SIZE);

            int rowIndex = scrollLevel + i;
            if (rowIndex < this.rows.size() && this.rows.get(rowIndex) instanceof SlotsRow) {
                int invV = first ? V_INV_TOP : (last ? V_INV_BOT : V_INV_MID);
                int invW = SLOT_LEFT + ROW_H * COLUMNS - 1;
                guiGraphics.blit(TEXTURE, offsetX, currentY, 0, invV, invW, ROW_H, TEX_SIZE, TEX_SIZE);
            }
            currentY += ROW_H;
        }
    }

    // ------------------------------------------------------------------
    // 前景绘制（面板相对坐标）
    // ------------------------------------------------------------------

    @Override
    public void drawFG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY) {
        int mx = mouseX - offsetX;
        int my = mouseY - offsetY;
        int textColor = this.style.getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB();
        int scrollLevel = this.scrollbar.getCurrentScroll();
        boolean useLargeFonts = AEConfig.instance().isUseLargeFonts();
        AmountFormat slotFormat = useLargeFonts ? AmountFormat.SLOT_LARGE_FONT : AmountFormat.SLOT;

        for (int i = 0; i < this.visibleRows; i++) {
            int rowIndex = scrollLevel + i;
            if (rowIndex >= this.rows.size()) {
                break;
            }
            int rowTop = HEADER_H + i * ROW_H;
            Row row = this.rows.get(rowIndex);
            if (row instanceof HeaderRow header) {
                drawHeaderRow(guiGraphics, header, rowTop, mx, my, textColor);
            } else if (row instanceof SlotsRow slotsRow) {
                drawSlotsRow(guiGraphics, slotsRow, i, mx, my, slotFormat, useLargeFonts);
            }
        }

        if (this.craftingStatusBtn != null && this.menu.activeCraftingJobs > 0) {
            int cx = this.craftingStatusBtn.getX() + (this.craftingStatusBtn.getWidth() - 18) / 2;
            int cy = this.craftingStatusBtn.getY() + (this.craftingStatusBtn.getHeight() - 18) / 2;
            StackSizeRenderer.renderSizeLabel(
                    guiGraphics,
                    this.font,
                    (float) (cx - offsetX),
                    (float) (cy - offsetY),
                    String.valueOf(this.menu.activeCraftingJobs));
        }

        if (!this.menu.networkAvailable) {
            int listH = this.visibleRows * ROW_H;
            guiGraphics.fill(LIST_LEFT, HEADER_H, LIST_RIGHT, HEADER_H + listH, COL_OFFLINE_BG);
            Component offline = Component.translatable("gui.ae_monitornet.unit_terminal.offline");
            int tw = this.font.width(offline);
            guiGraphics.drawString(this.font, offline,
                    LIST_LEFT + (LIST_RIGHT - LIST_LEFT - tw) / 2,
                    HEADER_H + (listH - this.font.lineHeight) / 2,
                    COL_OFFLINE_TEXT, true);
        }
    }

    private static boolean hasConfigButton(StorageUnitSnapshot.Unit unit) {
        return unit.canOpenUi() || unit.canEditPriority();
    }

    private static int configButtonLeft(StorageUnitSnapshot.Unit unit) {
        return unit.hasPos() ? CONFIG_BTN_LEFT : LOCATE_BTN_LEFT;
    }

    private void drawHeaderRow(GuiGraphics guiGraphics, HeaderRow header, int rowTop, int mx, int my, int textColor) {
        StorageUnitSnapshot.Unit unit = header.unit();
        boolean rowHovered = mx >= LIST_LEFT && mx < LIST_RIGHT && my >= rowTop && my < rowTop + ROW_H;
        if (rowHovered) {
            guiGraphics.fill(LIST_LEFT, rowTop, LIST_RIGHT, rowTop + ROW_H, COL_HEADER_HOVER);
        }

        // 最左侧：14×14 折叠/展开精灵按钮（复用 WidgetSprites.SHEET 短按钮底图 + unit_terminal_icons 箭头）
        int toggleState = headerButtonState(unit.unitId(), 3, mx, my, TOGGLE_BTN_LEFT, rowTop + 2);
        WidgetSprites.drawButton(guiGraphics, false, toggleState, TOGGLE_BTN_LEFT, rowTop + 2);
        int toggleDy = toggleState == WidgetSprites.STATE_PRESSED ? 1 : 0;
        guiGraphics.blit(TOGGLE_ICON_SHEET, TOGGLE_BTN_LEFT + 3, rowTop + 5 + toggleDy,
                header.collapsed() ? 8 : 0, 0, 8, 8, TOGGLE_ICON_SHEET_SIZE, TOGGLE_ICON_SHEET_SIZE);

        int titleX = 24;
        if (unit.icon() != null && AEKeyRendering.get(unit.icon().getType()) != null) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(24.0F, rowTop + 3.0F, 0.0F);
            guiGraphics.pose().scale(0.75F, 0.75F, 1.0F);
            AEKeyRendering.drawInGui(Minecraft.getInstance(), guiGraphics, 0, 0, unit.icon());
            guiGraphics.pose().popPose();
            titleX = 38;
        }

        int rightAnchor = LIST_RIGHT - 3;

        // 最右侧：14×14 定位短按钮（复用 WidgetSprites.SHEET）
        if (unit.hasPos()) {
            int locateState = headerButtonState(unit.unitId(), 2, mx, my, LOCATE_BTN_LEFT, rowTop + 2);
            WidgetSprites.drawButtonWithIcon(guiGraphics, locateState, LOCATE_BTN_LEFT, rowTop + 2,
                    WidgetSprites.ICON_LOCATE_U, WidgetSprites.ICON_LOCATE_V,
                    WidgetSprites.ICON_LOCATE_W, WidgetSprites.ICON_LOCATE_H,
                    WidgetSprites.ICON_LOCATE_DX, WidgetSprites.ICON_LOCATE_DY);
            rightAnchor = LOCATE_BTN_LEFT - 2;
        }

        // 定位按钮左侧：14×14 配置短按钮（同样复用 WidgetSprites.SHEET 短按钮底图 + 齿轮图标）
        if (hasConfigButton(unit)) {
            int cfgLeft = configButtonLeft(unit);
            int cfgState = headerButtonState(unit.unitId(), 1, mx, my, cfgLeft, rowTop + 2);
            WidgetSprites.drawButton(guiGraphics, false, cfgState, cfgLeft, rowTop + 2);
            float pressDy = cfgState == WidgetSprites.STATE_PRESSED ? 1.0F : 0.0F;
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(cfgLeft + 2.0F, rowTop + 4.0F + pressDy, 0.0F);
            guiGraphics.pose().scale(0.625F, 0.625F, 1.0F);
            Icon.COG.getBlitter().dest(0, 0).blit(guiGraphics);
            guiGraphics.pose().popPose();
            rightAnchor = cfgLeft - 3;
        }

        // 状态条或种类数徽标
        int titleRightLimit;
        if (unit.totalSlots() > 0) {
            int barRight = rightAnchor;
            int barLeft = barRight - BAR_WIDTH;
            guiGraphics.fill(barLeft, rowTop + 6, barRight, rowTop + 12, COL_BAR_BORDER);
            guiGraphics.fill(barLeft + 1, rowTop + 7, barRight - 1, rowTop + 11, COL_BAR_BG);
            int filled = Math.round((float) BAR_INNER_W * Math.min(unit.usedSlots(), unit.totalSlots())
                    / unit.totalSlots());
            if (filled > 0) {
                int barColor = switch (unit.fullnessState()) {
                    case 2 -> COL_BAR_FULL;
                    case 1 -> COL_BAR_WARN;
                    default -> COL_BAR_OK;
                };
                guiGraphics.fill(barLeft + 1, rowTop + 7, barLeft + 1 + filled, rowTop + 11, barColor);
            }
            titleRightLimit = barLeft - 3;
        } else {
            String countBadge = String.valueOf(header.displayTypes());
            int badgeW = this.font.width(countBadge);
            guiGraphics.drawString(this.font, countBadge, rightAnchor - badgeW, rowTop + 5, COL_COUNT_DIM, false);
            titleRightLimit = rightAnchor - badgeW - 4;
        }

        int maxTitleW = Math.max(16, titleRightLimit - titleX);
        FormattedCharSequence clipped = Language.getInstance().getVisualOrder(
                this.font.substrByWidth(Component.literal(unit.title()), maxTitleW));
        guiGraphics.drawString(this.font, clipped, titleX, rowTop + 5, textColor, false);
    }

    private int headerButtonState(int unitId, int btnKind, int mx, int my, int bx, int by) {
        boolean hovered = mx >= bx && mx < bx + BTN_SIZE && my >= by && my < by + BTN_SIZE;
        if (this.pressedBtn == btnKind && this.pressedUnitId == unitId) {
            return hovered ? WidgetSprites.STATE_PRESSED : WidgetSprites.STATE_NORMAL;
        }
        return hovered ? WidgetSprites.STATE_HOVER : WidgetSprites.STATE_NORMAL;
    }

    private void drawSlotsRow(GuiGraphics guiGraphics, SlotsRow slotsRow, int visualRow, int mx, int my,
            AmountFormat slotFormat, boolean useLargeFonts) {
        int sy = (visualRow + 1) * ROW_H;
        Minecraft mc = Minecraft.getInstance();
        boolean holdingItem = !this.menu.getCarried().isEmpty();
        for (int col = 0; col < COLUMNS; col++) {
            int sx = SLOT_LEFT + col * ROW_H;
            if (col < slotsRow.count()) {
                StorageUnitSnapshot.Entry entry = slotsRow.entries().get(slotsRow.offset() + col);
                if (AEKeyRendering.get(entry.key().getType()) != null) {
                    AEKeyRendering.drawInGui(mc, guiGraphics, sx, sy, entry.key());
                }
                String amtText = entry.key().formatAmount(entry.amount(), slotFormat);
                StackSizeRenderer.renderSizeLabel(guiGraphics, this.font, sx, sy, amtText, useLargeFonts);
            }

            if ((col < slotsRow.count() || holdingItem)
                    && mx >= sx && mx < sx + 16 && my >= sy && my < sy + 16) {
                guiGraphics.pose().pushPose();
                guiGraphics.pose().translate(0.0F, 0.0F, 210.0F);
                guiGraphics.fill(sx, sy, sx + 16, sy + 16, COL_SLOT_HOVER);
                guiGraphics.pose().popPose();
            }
        }
    }

    // ------------------------------------------------------------------
    // 悬停提示（绝对坐标）
    // ------------------------------------------------------------------

    @Override
    protected void renderTooltip(GuiGraphics guiGraphics, int x, int y) {
        if (this.hoveredSlot == null) {
            int mx = x - this.leftPos;
            int my = y - this.topPos;
            if (isInsideList(mx, my)) {
                Row row = rowAt(my);
                ItemStack carried = this.menu.getCarried();
                if (!carried.isEmpty()) {
                    if (resolveInsertUnitId(row) > 0) {
                        EmptyingAction emptyingAction = ContainerItemStrategies.getEmptyingAction(carried);
                        if (emptyingAction != null) {
                            this.drawTooltip(guiGraphics, x, y,
                                    Tooltips.getEmptyingTooltip(ButtonToolTips.StoreAction, carried, emptyingAction));
                            return;
                        }
                    }
                } else {
                    if (row instanceof HeaderRow header) {
                        renderHeaderTooltip(guiGraphics, header, mx, x, y);
                        return;
                    } else if (row instanceof SlotsRow slotsRow) {
                        StorageUnitSnapshot.Entry entry = entryAt(slotsRow, mx, my);
                        if (entry != null) {
                            renderEntryTooltip(guiGraphics, entry, x, y);
                            return;
                        }
                    }
                }
            }
        }
        super.renderTooltip(guiGraphics, x, y);
    }

    private void renderHeaderTooltip(GuiGraphics guiGraphics, HeaderRow header, int mx, int x, int y) {
        StorageUnitSnapshot.Unit unit = header.unit();
        if (unit.hasPos() && mx >= LOCATE_BTN_LEFT && mx < LOCATE_BTN_RIGHT) {
            guiGraphics.renderComponentTooltip(this.font,
                    List.of(Component.translatable("gui.ae_monitornet.unit_terminal.tip.locate")), x, y);
            return;
        }
        if (hasConfigButton(unit)) {
            int cfgLeft = configButtonLeft(unit);
            if (mx >= cfgLeft && mx < cfgLeft + BTN_SIZE) {
                List<Component> tip = new ArrayList<>(2);
                if (unit.canOpenUi() && isUnitLoadedOnClient(unit)) {
                    tip.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.config_open"));
                    if (unit.canEditPriority()) {
                        tip.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.config_priority_shift",
                                unit.priority()).withStyle(ChatFormatting.GRAY));
                    }
                } else if (unit.canEditPriority()) {
                    tip.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.config_priority_only",
                            unit.priority()));
                } else {
                    tip.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.config_out_of_range")
                            .withStyle(ChatFormatting.GRAY));
                }
                guiGraphics.renderComponentTooltip(this.font, tip, x, y);
                return;
            }
        }

        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(unit.title()).withStyle(ChatFormatting.WHITE));
        lines.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.priority", unit.priority())
                .withStyle(ChatFormatting.GRAY));
        if (unit.totalSlots() > 0) {
            lines.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.slots",
                    unit.usedSlots(), unit.totalSlots()).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.types", unit.totalTypes())
                .withStyle(ChatFormatting.GRAY));
        if (unit.hasPos()) {
            lines.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.pos",
                    unit.pos().toShortString()).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (unit.truncated()) {
            lines.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.truncated")
                    .withStyle(ChatFormatting.YELLOW));
        }
        lines.add(Component.translatable(header.collapsed()
                        ? "gui.ae_monitornet.unit_terminal.tip.click_expand"
                        : "gui.ae_monitornet.unit_terminal.tip.click_collapse")
                .withStyle(ChatFormatting.DARK_GRAY));
        guiGraphics.renderComponentTooltip(this.font, lines, x, y);
    }

    private void renderEntryTooltip(GuiGraphics guiGraphics, StorageUnitSnapshot.Entry entry, int x, int y) {
        List<Component> lines = new ArrayList<>(AEKeyRendering.getTooltip(entry.key()));
        lines.add(Component.translatable("gui.ae_monitornet.unit_terminal.tip.stored",
                entry.key().formatAmount(entry.amount(), AmountFormat.FULL)).withStyle(ChatFormatting.GRAY));
        if (entry.key() instanceof AEItemKey itemKey) {
            ItemStack stack = itemKey.getReadOnlyStack();
            guiGraphics.renderTooltip(this.font, lines, stack.getTooltipImage(), stack, x, y);
        } else {
            guiGraphics.renderComponentTooltip(this.font, lines, x, y);
        }
    }

    // ------------------------------------------------------------------
    // 鼠标与键盘交互
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1 && this.searchField.isVisible() && this.searchField.isMouseOver(mouseX, mouseY)) {
            this.searchField.setValue("");
            return super.mouseClicked(mouseX, mouseY, 0);
        }

        int mx = (int) mouseX - this.leftPos;
        int my = (int) mouseY - this.topPos;
        if (isInsideList(mx, my)) {
            Row row = rowAt(my);
            ItemStack carried = this.menu.getCarried();

            if (row instanceof HeaderRow header) {
                StorageUnitSnapshot.Unit unit = header.unit();
                if (button == 0 && mx >= TOGGLE_BTN_LEFT && mx < TOGGLE_BTN_LEFT + BTN_SIZE) {
                    this.pressedUnitId = unit.unitId();
                    this.pressedBtn = 3;
                    return true;
                }
                if (button == 0 && unit.hasPos() && mx >= LOCATE_BTN_LEFT && mx < LOCATE_BTN_RIGHT) {
                    this.pressedUnitId = unit.unitId();
                    this.pressedBtn = 2;
                    return true;
                }
                if (button == 0 && hasConfigButton(unit)) {
                    int cfgLeft = configButtonLeft(unit);
                    if (mx >= cfgLeft && mx < cfgLeft + BTN_SIZE) {
                        this.pressedUnitId = unit.unitId();
                        this.pressedBtn = 1;
                        return true;
                    }
                }
                if (!carried.isEmpty() && (button == 0 || button == 1)) {
                    handleGridClick(row, 0, null, button);
                    return true;
                }
                if (button == 0) {
                    toggleUnitCollapse(unit.unitId());
                }
                return true;
            }

            int unitId = 0;
            AEKey clickedKey = null;
            if (row instanceof SlotsRow slotsRow) {
                unitId = slotsRow.unitId();
                StorageUnitSnapshot.Entry entry = entryAt(slotsRow, mx, my);
                if (entry != null) {
                    clickedKey = entry.key();
                }
            }
            handleGridClick(row, unitId, clickedKey, button);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.pressedBtn != 0) {
            int unitId = this.pressedUnitId;
            int kind = this.pressedBtn;
            this.pressedUnitId = -1;
            this.pressedBtn = 0;

            int mx = (int) mouseX - this.leftPos;
            int my = (int) mouseY - this.topPos;
            if (isInsideList(mx, my) && rowAt(my) instanceof HeaderRow header && header.unit().unitId() == unitId) {
                StorageUnitSnapshot.Unit unit = header.unit();
                if (kind == 3 && mx >= TOGGLE_BTN_LEFT && mx < TOGGLE_BTN_LEFT + BTN_SIZE) {
                    toggleUnitCollapse(unitId);
                } else if (kind == 2 && unit.hasPos() && mx >= LOCATE_BTN_LEFT && mx < LOCATE_BTN_RIGHT) {
                    sendUnitAction(unitId, StorageUnitActionPacket.ACTION_LOCATE, 0, null);
                } else if (kind == 1 && hasConfigButton(unit)) {
                    int cfgLeft = configButtonLeft(unit);
                    if (mx >= cfgLeft && mx < cfgLeft + BTN_SIZE) {
                        onConfigButtonClicked(unit);
                    }
                }
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void toggleUnitCollapse(int unitId) {
        if (!this.activeSearchQuery.isBlank()) {
            if (!this.searchCollapsedIds.remove(unitId)) {
                this.searchCollapsedIds.add(unitId);
            }
            rebuildRows();
        } else {
            sendUnitAction(unitId, StorageUnitActionPacket.ACTION_TOGGLE_COLLAPSE, 0, null);
        }
    }

    private void onConfigButtonClicked(StorageUnitSnapshot.Unit unit) {
        if (!hasShiftDown() && unit.canOpenUi() && isUnitLoadedOnClient(unit)) {
            sendUnitAction(unit.unitId(), StorageUnitActionPacket.ACTION_OPEN_UNIT_UI, 0, null);
            return;
        }
        if (unit.canEditPriority()) {
            this.switchToScreen(new StorageUnitPriorityScreen<>(this, unit));
        }
    }

    private static boolean isUnitLoadedOnClient(StorageUnitSnapshot.Unit unit) {
        if (!unit.hasPos()) {
            return false;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().toString().equals(unit.dimension())) {
            return false;
        }
        return level.getBlockEntity(unit.pos()) != null;
    }

    private int resolveInsertUnitId(@Nullable Row hoveredRow) {
        if (this.expandedUnitCount <= 0) {
            return 0;
        }
        if (this.expandedUnitCount == 1) {
            return this.soleExpandedUnitId;
        }
        if (hoveredRow instanceof SlotsRow slotsRow) {
            return slotsRow.unitId();
        }
        if (hoveredRow instanceof HeaderRow header && !header.collapsed()) {
            return header.unit().unitId();
        }
        return 0;
    }

    private void handleGridClick(@Nullable Row hoveredRow, int unitId, @Nullable AEKey clickedKey, int button) {
        boolean shift = hasShiftDown();
        ItemStack carried = this.menu.getCarried();

        if (button == 0 && clickedKey != null && ContainerItemStrategies.isKeySupported(clickedKey)) {
            byte action = shift
                    ? StorageUnitActionPacket.ACTION_FILL_CONTAINER_ALL
                    : StorageUnitActionPacket.ACTION_FILL_CONTAINER;
            sendUnitAction(unitId, action, 0, clickedKey);
            return;
        }

        if (!carried.isEmpty() && (button == 0 || button == 1)) {
            int insertUnitId = resolveInsertUnitId(hoveredRow);
            if (insertUnitId <= 0) {
                return;
            }
            if (button == 1 && ContainerItemStrategies.getEmptyingAction(carried) != null) {
                byte action = shift
                        ? StorageUnitActionPacket.ACTION_EMPTY_CONTAINER_ALL
                        : StorageUnitActionPacket.ACTION_EMPTY_CONTAINER;
                sendUnitAction(insertUnitId, action, 0, null);
            } else {
                byte action = button == 1
                        ? StorageUnitActionPacket.ACTION_RIGHT_CLICK
                        : StorageUnitActionPacket.ACTION_LEFT_CLICK;
                sendUnitAction(insertUnitId, action, 0, null);
            }
            return;
        }

        if (clickedKey == null) {
            return;
        }

        if (Minecraft.getInstance().options.keyPickItem.matchesMouse(button)) {
            if (getPlayer().getAbilities().instabuild) {
                sendUnitAction(unitId, StorageUnitActionPacket.ACTION_CREATIVE_CLONE, 0, clickedKey);
            }
            return;
        }

        if (button == 0) {
            byte action = shift
                    ? StorageUnitActionPacket.ACTION_SHIFT_LEFT
                    : StorageUnitActionPacket.ACTION_LEFT_CLICK;
            sendUnitAction(unitId, action, 0, clickedKey);
        } else if (button == 1) {
            byte action = shift
                    ? StorageUnitActionPacket.ACTION_PICKUP_SINGLE
                    : StorageUnitActionPacket.ACTION_RIGHT_CLICK;
            sendUnitAction(unitId, action, 0, clickedKey);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0.0 && hasShiftDown()) {
            int mx = (int) mouseX - this.leftPos;
            int my = (int) mouseY - this.topPos;
            if (isInsideList(mx, my)) {
                Row row = rowAt(my);
                int times = Math.max(1, (int) Math.abs(scrollY));
                if (scrollY > 0.0 && row instanceof SlotsRow slotsRow) {
                    StorageUnitSnapshot.Entry entry = entryAt(slotsRow, mx, my);
                    if (entry != null) {
                        for (int i = 0; i < times; i++) {
                            sendUnitAction(slotsRow.unitId(),
                                    StorageUnitActionPacket.ACTION_PICKUP_SINGLE, 0, entry.key());
                        }
                        return true;
                    }
                }
                if (scrollY < 0.0 && !this.menu.getCarried().isEmpty()) {
                    int insertUnitId = resolveInsertUnitId(row);
                    if (insertUnitId > 0) {
                        for (int i = 0; i < times; i++) {
                            sendUnitAction(insertUnitId, StorageUnitActionPacket.ACTION_INSERT_SINGLE, 0, null);
                        }
                        return true;
                    }
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        if (character == ' ' && this.searchField.isVisible() && this.searchField.getValue().isEmpty()) {
            return true;
        }
        return super.charTyped(character, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.searchField.isFocused() && keyCode == 257) {
            this.searchField.setFocused(false);
            this.setFocused(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ------------------------------------------------------------------
    // 命中测试与发包辅助
    // ------------------------------------------------------------------

    private boolean isInsideList(int mx, int my) {
        return mx >= LIST_LEFT && mx < LIST_RIGHT
                && my >= HEADER_H && my < HEADER_H + this.visibleRows * ROW_H;
    }

    @Nullable
    private Row rowAt(int my) {
        int visualRow = (my - HEADER_H) / ROW_H;
        if (visualRow < 0 || visualRow >= this.visibleRows) {
            return null;
        }
        int rowIndex = this.scrollbar.getCurrentScroll() + visualRow;
        return rowIndex >= 0 && rowIndex < this.rows.size() ? this.rows.get(rowIndex) : null;
    }

    @Nullable
    private StorageUnitSnapshot.Entry entryAt(SlotsRow slotsRow, int mx, int my) {
        int relX = mx - SLOT_LEFT;
        if (relX < 0) {
            return null;
        }
        int col = relX / ROW_H;
        if (col < 0 || col >= slotsRow.count() || (relX % ROW_H) >= 16) {
            return null;
        }
        int relY = (my - HEADER_H) % ROW_H;
        if (relY < 1 || relY >= 17) {
            return null;
        }
        return slotsRow.entries().get(slotsRow.offset() + col);
    }

    void sendSetUnitPriority(int unitId, int newPriority) {
        sendUnitAction(unitId, StorageUnitActionPacket.ACTION_SET_PRIORITY, newPriority, null);
    }

    private void sendUnitAction(int unitId, byte action, int arg, @Nullable AEKey key) {
        MonitorNetNetwork.sendUnitActionToServer(
                new StorageUnitActionPacket(this.menu.containerId, action, unitId, arg, key));
    }

    // ------------------------------------------------------------------
    // 内部行模型与侧栏按钮
    // ------------------------------------------------------------------

    private sealed interface Row permits HeaderRow, SlotsRow {
    }

    private record HeaderRow(StorageUnitSnapshot.Unit unit, int displayTypes, boolean collapsed) implements Row {
    }

    private record SlotsRow(int unitId, List<StorageUnitSnapshot.Entry> entries, int offset, int count)
            implements Row {
    }

    private final class UnitSortButton extends IconButton {

        UnitSortButton() {
            super(btn -> cycleUnitSort(isHandlingRightClick() || hasShiftDown()));
        }

        @Override
        protected Icon getIcon() {
            return switch (currentUnitSortOrder()) {
                case 1 -> Icon.ARROW_UP;
                case 2 -> Icon.SORT_BY_NAME;
                case 3 -> Icon.VIEW_MODE_STORED;
                case 4 -> Icon.FULLNESS_HALF;
                default -> Icon.PRIORITY;
            };
        }

        @Override
        public List<Component> getTooltipMessage() {
            int mode = currentUnitSortOrder();
            return List.of(
                    Component.translatable("gui.ae_monitornet.unit_terminal.unit_sort"),
                    Component.translatable("gui.ae_monitornet.unit_terminal.unit_sort." + mode)
                            .withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.ae_monitornet.unit_terminal.unit_sort.hint")
                            .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private final class CollapseAllButton extends IconButton {

        CollapseAllButton() {
            super(btn -> {
                boolean expand = isAllCollapsed();
                searchCollapsedIds.clear();
                sendUnitAction(expand ? -2 : -1, StorageUnitActionPacket.ACTION_TOGGLE_COLLAPSE, 0, null);
            });
        }

        @Override
        protected Icon getIcon() {
            return isAllCollapsed() ? Icon.PATTERN_ACCESS_SHOW : Icon.PATTERN_ACCESS_HIDE;
        }

        @Override
        public List<Component> getTooltipMessage() {
            return List.of(Component.translatable(isAllCollapsed()
                    ? "gui.ae_monitornet.unit_terminal.tip.expand_all"
                    : "gui.ae_monitornet.unit_terminal.tip.collapse_all"));
        }
    }
}
