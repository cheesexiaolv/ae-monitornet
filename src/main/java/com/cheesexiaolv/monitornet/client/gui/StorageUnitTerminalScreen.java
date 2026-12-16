package com.cheesexiaolv.monitornet.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.behaviors.EmptyingAction;
import appeng.api.client.AEKeyRendering;
import appeng.api.config.Settings;
import appeng.api.config.SortOrder;
import appeng.api.config.TerminalStyle;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.Icon;
import appeng.client.gui.me.common.StackSizeRenderer;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AETextField;
import appeng.client.gui.widgets.IconButton;
import appeng.client.gui.widgets.Scrollbar;
import appeng.client.gui.widgets.SettingToggleButton;
import appeng.core.AEConfig;
import appeng.core.localization.ButtonToolTips;
import appeng.core.localization.GuiText;
import appeng.core.localization.Tooltips;

/**
 * ME 存储单元终端客户端界面（私有化面板贴图 {@code ae_monitornet:textures/gui/storage_unit_terminal.png}）。
 *
 * <ul>
 *   <li>分组标题行：折叠/展开箭头、单元图标、名称、槽位占用状态条（或种类数）、世界定位按钮；</li>
 *   <li>物品格行：展开的存储单元每行固定显示完整 9 格（空单元也保留 1 行 9 空格，未占满行空着即可）；</li>
 *   <li>定向存入：仅已展开的存储单元可存入——仅展开 1 栏时终端任意位置可存入该栏；展开多栏时光标须移至对应区域，
 *       且存满时不自动转移至其他单元；</li>
 *   <li>左侧工具栏：终端尺寸（短/中/长/满）、组内排序（数量/名称/模组）、全部折叠/展开。</li>
 * </ul>
 */
public class StorageUnitTerminalScreen extends AEBaseScreen<StorageUnitTerminalMenu> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "textures/gui/storage_unit_terminal.png");
    private static final int TEX_SIZE = 256;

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

    // ---- 分组标题行内坐标（面板相对）----
    private static final int LOCATE_BTN_LEFT = 156;
    private static final int LOCATE_BTN_RIGHT = 168;
    private static final int BAR_LEFT = 124;
    private static final int BAR_RIGHT = 154;
    private static final int BAR_INNER_W = 28;

    private static final int COL_ARROW = 0xFF4B4B4B;
    private static final int COL_HEADER_HOVER = 0x24FFFFFF;
    private static final int COL_LOCATE_HOVER = 0x3CFFFFFF;
    private static final int COL_SLOT_HOVER = 0x80FFFFFF;
    private static final int COL_BAR_BORDER = 0xFF3A3A3A;
    private static final int COL_BAR_BG = 0xFF1E1E1E;
    private static final int COL_BAR_OK = 0xFF3CB371;
    private static final int COL_BAR_WARN = 0xFFE69138;
    private static final int COL_BAR_FULL = 0xFFD94848;
    private static final int COL_COUNT_DIM = 0xFF666666;
    private static final int COL_OFFLINE_BG = 0x60000000;
    private static final int COL_OFFLINE_TEXT = 0xFFFF6B6B;

    private final Scrollbar scrollbar;
    private final AETextField searchField;
    private final SettingToggleButton<TerminalStyle> styleButton;
    private final SettingToggleButton<SortOrder> sortButton;
    private final CollapseAllButton collapseAllButton;

    private final List<Row> rows = new ArrayList<>();
    private final Map<AEKey, String> lowerNameCache = new HashMap<>();
    private final Set<Integer> searchCollapsedIds = new HashSet<>();

    private int visibleRows = 4;
    private int styleOverride = -1;
    private int sortOverride = -1;
    private int lastRevision = -1;
    private int lastSyncedSort = -1;
    private boolean lastSearchActive;
    private int expandedUnitCount;
    private int soleExpandedUnitId;

    public StorageUnitTerminalScreen(StorageUnitTerminalMenu menu, Inventory playerInventory, Component title,
            ScreenStyle style) {
        super(menu, playerInventory, title, style);
        this.imageWidth = GUI_WIDTH;

        this.scrollbar = this.widgets.addScrollBar("scrollbar", Scrollbar.BIG);
        this.searchField = this.widgets.addTextField("search");
        this.searchField.setPlaceholder(GuiText.SearchPlaceholder.text());
        this.searchField.setResponder(this::onSearchChanged);

        this.styleButton = this.addToLeftToolbar(new SettingToggleButton<>(
                Settings.TERMINAL_STYLE, currentStyle(), this::toggleTerminalStyle));
        this.sortButton = this.addToLeftToolbar(new SettingToggleButton<>(
                Settings.SORT_BY,
                currentSortBy(),
                order -> order == SortOrder.AMOUNT || order == SortOrder.NAME || order == SortOrder.MOD,
                this::toggleSortOrder));
        this.collapseAllButton = this.addToLeftToolbar(new CollapseAllButton());
    }

    @Override
    protected void init() {
        int maxRows = Math.max(2, (this.height - HEADER_H - FOOTER_H - 54) / ROW_H);
        this.visibleRows = Math.max(2, Math.min(maxRows, currentStyle().getRows(maxRows)));
        this.imageHeight = HEADER_H + FOOTER_H + this.visibleRows * ROW_H;

        super.init();

        resetScrollbar();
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

    private void onSearchChanged(String raw) {
        boolean active = raw != null && !raw.isBlank();
        if (!active) {
            this.searchCollapsedIds.clear();
        }
        if (active != this.lastSearchActive) {
            this.lastSearchActive = active;
            sendUnitAction(active ? 1 : 0, StorageUnitActionPacket.ACTION_SET_SEARCH_ACTIVE, null);
        }
        rebuildRows();
    }

    private void reinitialize() {
        this.children().removeAll(this.renderables);
        this.renderables.clear();
        this.init();
    }

    private void resetScrollbar() {
        this.scrollbar.setHeight(this.visibleRows * ROW_H - 2);
        this.scrollbar.setRange(0, Math.max(0, this.rows.size() - this.visibleRows), 2);
    }

    // ------------------------------------------------------------------
    // 行模型重建（筛选 / 排序 / 切片）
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

        String query = this.searchField.getValue().trim().toLowerCase(Locale.ROOT);
        boolean searching = !query.isEmpty();
        boolean modSearch = searching && query.startsWith("@") && query.length() > 1;
        String modQuery = modSearch ? query.substring(1) : "";
        Comparator<StorageUnitSnapshot.Entry> comparator = entryComparator(currentSortBy());

        for (StorageUnitSnapshot.Unit unit : units) {
            List<StorageUnitSnapshot.Entry> filtered;
            if (!searching) {
                if (unit.collapsed()) {
                    this.rows.add(new HeaderRow(unit, unit.totalTypes(), true));
                    continue;
                }
                filtered = new ArrayList<>(unit.entries());
            } else {
                boolean titleMatches = !modSearch && unit.title().toLowerCase(Locale.ROOT).contains(query);
                filtered = new ArrayList<>();
                for (StorageUnitSnapshot.Entry entry : unit.entries()) {
                    if (matchesSearch(entry.key(), query, modSearch, modQuery)) {
                        filtered.add(entry);
                    }
                }
                if (!titleMatches && filtered.isEmpty()) {
                    continue;
                }
                if (titleMatches && filtered.isEmpty() && !unit.entries().isEmpty()) {
                    filtered.addAll(unit.entries());
                }
            }

            boolean collapsed = searching
                    ? this.searchCollapsedIds.contains(unit.unitId())
                    : unit.collapsed();
            int displayTypes = searching ? filtered.size() : unit.totalTypes();
            this.rows.add(new HeaderRow(unit, displayTypes, collapsed));

            if (!collapsed) {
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

    private Comparator<StorageUnitSnapshot.Entry> entryComparator(SortOrder sort) {
        return switch (sort) {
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
    // 每帧同步
    // ------------------------------------------------------------------

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();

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
        if (this.styleOverride >= 0 && this.styleOverride == this.menu.terminalStyle) {
            this.styleOverride = -1;
            this.styleButton.set(currentStyle());
        }
        if (needRebuild) {
            rebuildRows();
        }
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
                // 未占满的行仍绘制完整 9 格，多余槽位保持空白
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

    private void drawHeaderRow(GuiGraphics guiGraphics, HeaderRow header, int rowTop, int mx, int my, int textColor) {
        StorageUnitSnapshot.Unit unit = header.unit();
        boolean rowHovered = mx >= LIST_LEFT && mx < LIST_RIGHT && my >= rowTop && my < rowTop + ROW_H;
        if (rowHovered) {
            guiGraphics.fill(LIST_LEFT, rowTop, LIST_RIGHT, rowTop + ROW_H, COL_HEADER_HOVER);
        }

        // 折叠 / 展开像素三角箭头
        drawDisclosureTriangle(guiGraphics, 10, rowTop + 7, !header.collapsed());

        // 单元代表图标（12×12）
        int titleX = 18;
        if (unit.icon() != null && AEKeyRendering.get(unit.icon().getType()) != null) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(17.0F, rowTop + 3.0F, 0.0F);
            guiGraphics.pose().scale(0.75F, 0.75F, 1.0F);
            AEKeyRendering.drawInGui(Minecraft.getInstance(), guiGraphics, 0, 0, unit.icon());
            guiGraphics.pose().popPose();
            titleX = 31;
        }

        // 右侧定位图钉按钮
        if (unit.hasPos()) {
            boolean locateHover = mx >= LOCATE_BTN_LEFT && mx < LOCATE_BTN_RIGHT
                    && my >= rowTop + 2 && my < rowTop + ROW_H - 2;
            if (locateHover) {
                guiGraphics.fill(LOCATE_BTN_LEFT, rowTop + 2, LOCATE_BTN_RIGHT, rowTop + ROW_H - 2, COL_LOCATE_HOVER);
            }
            guiGraphics.blit(WidgetSprites.SHEET,
                    LOCATE_BTN_LEFT + 3, rowTop + 4,
                    WidgetSprites.ICON_LOCATE_U, WidgetSprites.ICON_LOCATE_V,
                    WidgetSprites.ICON_LOCATE_W, WidgetSprites.ICON_LOCATE_H,
                    WidgetSprites.SHEET_W, WidgetSprites.SHEET_H);
        }

        // 右侧容量/占用指示器
        int titleRightLimit = unit.hasPos() ? LOCATE_BTN_LEFT - 2 : LIST_RIGHT - 4;
        if (unit.totalSlots() > 0) {
            guiGraphics.fill(BAR_LEFT, rowTop + 6, BAR_RIGHT, rowTop + 12, COL_BAR_BORDER);
            guiGraphics.fill(BAR_LEFT + 1, rowTop + 7, BAR_RIGHT - 1, rowTop + 11, COL_BAR_BG);
            int filled = Math.round((float) BAR_INNER_W * Math.min(unit.usedSlots(), unit.totalSlots())
                    / unit.totalSlots());
            if (filled > 0) {
                int barColor = switch (unit.fullnessState()) {
                    case 2 -> COL_BAR_FULL;
                    case 1 -> COL_BAR_WARN;
                    default -> COL_BAR_OK;
                };
                guiGraphics.fill(BAR_LEFT + 1, rowTop + 7, BAR_LEFT + 1 + filled, rowTop + 11, barColor);
            }
            titleRightLimit = BAR_LEFT - 3;
        } else {
            String countBadge = String.valueOf(header.displayTypes());
            int badgeW = this.font.width(countBadge);
            int badgeRight = unit.hasPos() ? LOCATE_BTN_LEFT - 3 : LIST_RIGHT - 4;
            guiGraphics.drawString(this.font, countBadge, badgeRight - badgeW, rowTop + 5, COL_COUNT_DIM, false);
            titleRightLimit = badgeRight - badgeW - 4;
        }

        // 裁剪后的单元名称
        int maxTitleW = Math.max(16, titleRightLimit - titleX);
        FormattedCharSequence clipped = Language.getInstance().getVisualOrder(
                this.font.substrByWidth(Component.literal(unit.title()), maxTitleW));
        guiGraphics.drawString(this.font, clipped, titleX, rowTop + 5, textColor, false);
    }

    private static void drawDisclosureTriangle(GuiGraphics guiGraphics, int x, int y, boolean expanded) {
        if (expanded) {
            guiGraphics.fill(x, y, x + 5, y + 1, COL_ARROW);
            guiGraphics.fill(x + 1, y + 1, x + 4, y + 2, COL_ARROW);
            guiGraphics.fill(x + 2, y + 2, x + 3, y + 3, COL_ARROW);
        } else {
            guiGraphics.fill(x + 1, y - 1, x + 2, y + 4, COL_ARROW);
            guiGraphics.fill(x + 2, y, x + 3, y + 3, COL_ARROW);
            guiGraphics.fill(x + 3, y + 1, x + 4, y + 2, COL_ARROW);
        }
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
        if (button == 1 && this.searchField.isMouseOver(mouseX, mouseY)) {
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
                // 定位图钉按钮在空手/持物时都优先响应左键
                if (button == 0 && unit.hasPos() && mx >= LOCATE_BTN_LEFT && mx < LOCATE_BTN_RIGHT) {
                    sendUnitAction(unit.unitId(), StorageUnitActionPacket.ACTION_LOCATE, null);
                    return true;
                }
                // 光标持物时按定向存入规则尝试存入（仅 1 栏展开时任意位置可存，多栏时须点在已展开单元上）
                if (!carried.isEmpty() && (button == 0 || button == 1)) {
                    handleGridClick(row, 0, null, button);
                    return true;
                }
                if (button == 0) {
                    if (!this.searchField.getValue().isBlank()) {
                        if (!this.searchCollapsedIds.remove(unit.unitId())) {
                            this.searchCollapsedIds.add(unit.unitId());
                        }
                        rebuildRows();
                    } else {
                        sendUnitAction(unit.unitId(), StorageUnitActionPacket.ACTION_TOGGLE_COLLAPSE, null);
                    }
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

    /**
     * 解析当前光标位置对应的定向存入目标单元 ID：
     * <ul>
     *   <li>0 个展开单元 → 0（不允许存入）；</li>
     *   <li>恰好 1 个展开单元 → 返回该唯一展开单元（终端列表区任意位置均可存入）；</li>
     *   <li>2 个及以上展开单元 → 仅当光标位于某个已展开单元的标题行或槽位行上时返回该单元，否则 0。</li>
     * </ul>
     */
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

        // 1. 左键点击支持容器装填的资源（流体、化学品等）：从该单元装入桶/容器
        if (button == 0 && clickedKey != null && ContainerItemStrategies.isKeySupported(clickedKey)) {
            byte action = shift
                    ? StorageUnitActionPacket.ACTION_FILL_CONTAINER_ALL
                    : StorageUnitActionPacket.ACTION_FILL_CONTAINER;
            sendUnitAction(unitId, action, clickedKey);
            return;
        }

        // 2. 光标持物时的存入（含右键倒空流体容器与左/右键存物品）：严格定向存入目标展开单元
        if (!carried.isEmpty() && (button == 0 || button == 1)) {
            int insertUnitId = resolveInsertUnitId(hoveredRow);
            if (insertUnitId <= 0) {
                return;
            }
            if (button == 1 && ContainerItemStrategies.getEmptyingAction(carried) != null) {
                byte action = shift
                        ? StorageUnitActionPacket.ACTION_EMPTY_CONTAINER_ALL
                        : StorageUnitActionPacket.ACTION_EMPTY_CONTAINER;
                sendUnitAction(insertUnitId, action, null);
            } else {
                byte action = button == 1
                        ? StorageUnitActionPacket.ACTION_RIGHT_CLICK
                        : StorageUnitActionPacket.ACTION_LEFT_CLICK;
                sendUnitAction(insertUnitId, action, null);
            }
            return;
        }

        if (clickedKey == null) {
            return;
        }

        // 3. 创造中键克隆
        if (Minecraft.getInstance().options.keyPickItem.matchesMouse(button)) {
            if (getPlayer().getAbilities().instabuild) {
                sendUnitAction(unitId, StorageUnitActionPacket.ACTION_CREATIVE_CLONE, clickedKey);
            }
            return;
        }

        // 4. 空手取物：常规左/右键与 Shift 组合
        if (button == 0) {
            byte action = shift
                    ? StorageUnitActionPacket.ACTION_SHIFT_LEFT
                    : StorageUnitActionPacket.ACTION_LEFT_CLICK;
            sendUnitAction(unitId, action, clickedKey);
        } else if (button == 1) {
            byte action = shift
                    ? StorageUnitActionPacket.ACTION_PICKUP_SINGLE
                    : StorageUnitActionPacket.ACTION_RIGHT_CLICK;
            sendUnitAction(unitId, action, clickedKey);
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
                            sendUnitAction(slotsRow.unitId(), StorageUnitActionPacket.ACTION_PICKUP_SINGLE, entry.key());
                        }
                        return true;
                    }
                }
                if (scrollY < 0.0 && !this.menu.getCarried().isEmpty()) {
                    int insertUnitId = resolveInsertUnitId(row);
                    if (insertUnitId > 0) {
                        for (int i = 0; i < times; i++) {
                            sendUnitAction(insertUnitId, StorageUnitActionPacket.ACTION_INSERT_SINGLE, null);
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
        if (character == ' ' && this.searchField.getValue().isEmpty()) {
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

    private void sendUnitAction(int unitId, byte action, @Nullable AEKey key) {
        MonitorNetNetwork.sendUnitActionToServer(
                new StorageUnitActionPacket(this.menu.containerId, action, unitId, key));
    }

    // ------------------------------------------------------------------
    // 内部行模型与全部折叠按钮
    // ------------------------------------------------------------------

    private sealed interface Row permits HeaderRow, SlotsRow {
    }

    private record HeaderRow(StorageUnitSnapshot.Unit unit, int displayTypes, boolean collapsed) implements Row {
    }

    private record SlotsRow(int unitId, List<StorageUnitSnapshot.Entry> entries, int offset, int count)
            implements Row {
    }

    private final class CollapseAllButton extends IconButton {

        CollapseAllButton() {
            super(btn -> {
                boolean expand = isAllCollapsed();
                searchCollapsedIds.clear();
                sendUnitAction(expand ? -2 : -1, StorageUnitActionPacket.ACTION_TOGGLE_COLLAPSE, null);
            });
        }

        @Override
        protected Icon getIcon() {
            return isAllCollapsed() ? Icon.ARROW_DOWN : Icon.ARROW_UP;
        }

        @Override
        public List<Component> getTooltipMessage() {
            return List.of(Component.translatable(isAllCollapsed()
                    ? "gui.ae_monitornet.unit_terminal.tip.expand_all"
                    : "gui.ae_monitornet.unit_terminal.tip.collapse_all"));
        }
    }
}
