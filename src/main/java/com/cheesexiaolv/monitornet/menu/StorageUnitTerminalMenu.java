package com.cheesexiaolv.monitornet.menu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.Logic.RemoteReturnTracker;
import com.cheesexiaolv.monitornet.Logic.StorageUnitScanner;
import com.cheesexiaolv.monitornet.Logic.TerminalSettingsNbt;
import com.cheesexiaolv.monitornet.Parts.IStorageUnitTerminalHost;
import com.cheesexiaolv.monitornet.Parts.StorageUnitTerminalPart;
import com.cheesexiaolv.monitornet.network.MonitorNetNetwork;
import com.cheesexiaolv.monitornet.network.StorageUnitActionPacket;
import com.cheesexiaolv.monitornet.network.StorageUnitSnapshot;
import com.cheesexiaolv.monitornet.network.StorageUnitsPacket;
import com.cheesexiaolv.monitornet.network.TerminalRowsPacket;

import com.google.common.primitives.Ints;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import appeng.api.config.Actionable;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.storage.ISubMenuHost;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.api.util.KeyTypeSelection;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.ToolboxMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.interfaces.KeyTypeSelectionMenu;
import appeng.menu.locator.MenuHostLocator;
import appeng.menu.slot.RestrictedInputSlot;
import appeng.util.Platform;

/**
 * ME 存储单元终端（有线与无线共用）的服务端菜单。
 */
public class StorageUnitTerminalMenu extends AEBaseMenu implements KeyTypeSelectionMenu {

    /** 后台周期重扫间隔（10 tick = 0.5 秒；玩家交互后立即触发额外刷新）。 */
    private static final int SCAN_INTERVAL_TICKS = 10;
    /** 定位描边持续时间（200 tick = 10 秒）。 */
    private static final int LOCATE_HIGHLIGHT_TICKS = 200;

    public static final MenuType<StorageUnitTerminalMenu> TYPE = MenuTypeBuilder
            .create(StorageUnitTerminalMenu::new, StorageUnitTerminalPart.class)
            .withMenuTitle(host -> Component.translatable("item.ae_monitornet.storage_unit_terminal"))
            .build("storage_unit_terminal");

    @GuiSync(1)
    public int terminalStyle = TerminalSettingsNbt.DEFAULT_STYLE;
    @GuiSync(2)
    public int sortOrder = 0;
    @GuiSync(3)
    public boolean networkAvailable = true;
    @GuiSync(4)
    public int sortDir = 0;
    @GuiSync(5)
    public KeyTypeSelectionMenu.SyncedKeyTypes searchKeyTypes = defaultAllKeyTypes();
    @GuiSync(6)
    public int activeCraftingJobs = -1;
    @GuiSync(7)
    public int unitSortOrder = 0;

    private final IStorageUnitTerminalHost settingsHost;
    @Nullable
    private final ISubMenuHost subMenuHost;
    private final ToolboxMenu toolbox;
    private final List<RestrictedInputSlot> viewCellSlots;

    // ---- 服务端状态 ----
    private final Map<IGridNode, Integer> nodeIds = new IdentityHashMap<>();
    private final Map<Integer, StorageUnitScanner.DiscoveredUnit> activeUnits = new HashMap<>();
    private final Set<Integer> collapsedIds = new HashSet<>();
    private int nextUnitId = 1;
    private boolean searchActive;
    private boolean dirtyImmediate = true;
    private int scanCooldown;
    @Nullable
    private List<StorageUnitSnapshot.Unit> lastSentUnits;

    // ---- 客户端状态 ----
    private List<StorageUnitSnapshot.Unit> clientUnits = List.of();
    private int clientRevision;

    public StorageUnitTerminalMenu(int id, Inventory playerInventory, StorageUnitTerminalPart part) {
        this(TYPE, id, playerInventory, part, part);
    }

    protected StorageUnitTerminalMenu(MenuType<?> menuType, int id, Inventory playerInventory,
            Object host, IStorageUnitTerminalHost settingsHost) {
        super(menuType, id, playerInventory, host);
        this.settingsHost = settingsHost;
        this.subMenuHost = host instanceof ISubMenuHost smh ? smh : null;

        InternalInventory viewCellInv = settingsHost.getViewCellStorage();
        if (viewCellInv != null) {
            var slots = new ArrayList<RestrictedInputSlot>(viewCellInv.size());
            for (int i = 0; i < viewCellInv.size(); i++) {
                var slot = new RestrictedInputSlot(RestrictedInputSlot.PlacableItemType.VIEW_CELL, viewCellInv, i);
                this.addSlot(slot, SlotSemantics.VIEW_CELL);
                slots.add(slot);
            }
            this.viewCellSlots = Collections.unmodifiableList(slots);
        } else {
            this.viewCellSlots = List.of();
        }

        this.toolbox = new ToolboxMenu(this);
        createPlayerInventorySlots(playerInventory);

        registerClientAction("setTerminalStyle", Integer.class, this::setTerminalStyle);
        registerClientAction("setSortOrder", Integer.class, this::setSortOrder);
        registerClientAction("setSortDir", Integer.class, this::setSortDir);
        registerClientAction("setUnitSortOrder", Integer.class, this::setUnitSortOrder);

        this.terminalStyle = settingsHost.getTerminalStyle();
        this.sortOrder = settingsHost.getSortOrder();
        this.sortDir = settingsHost.getSortDir();
        this.unitSortOrder = settingsHost.getUnitSortOrder();
        if (!isClientSide()) {
            this.searchKeyTypes = new KeyTypeSelectionMenu.SyncedKeyTypes(
                    settingsHost.getKeyTypeSelection().enabled());
        }
    }

    @Nullable
    public ISubMenuHost getSubMenuHost() {
        return this.subMenuHost;
    }

    public ToolboxMenu getToolbox() {
        return this.toolbox;
    }

    public List<ItemStack> getViewCells() {
        if (this.viewCellSlots.isEmpty()) {
            return List.of();
        }
        List<ItemStack> result = new ArrayList<>(this.viewCellSlots.size());
        for (RestrictedInputSlot slot : this.viewCellSlots) {
            result.add(slot.getItem());
        }
        return result;
    }

    @Override
    public void broadcastChanges() {
        this.toolbox.tick();
        if (!isValidMenu() || isClientSide()) {
            return;
        }

        IGrid grid = getGrid();
        this.networkAvailable = grid != null;
        if (grid == null) {
            this.activeCraftingJobs = -1;
        } else {
            int activeJobs = 0;
            for (ICraftingCPU cpu : grid.getCraftingService().getCpus()) {
                if (cpu.isBusy()) {
                    activeJobs++;
                }
            }
            this.activeCraftingJobs = activeJobs;
        }

        if (this.dirtyImmediate || ++this.scanCooldown >= SCAN_INTERVAL_TICKS) {
            this.dirtyImmediate = false;
            this.scanCooldown = 0;
            refreshAndPush(grid);
        }

        this.searchKeyTypes = new KeyTypeSelectionMenu.SyncedKeyTypes(
                this.settingsHost.getKeyTypeSelection().enabled());
        super.broadcastChanges();
    }

    private void refreshAndPush(@Nullable IGrid grid) {
        if (!(getPlayer() instanceof ServerPlayer player)) {
            return;
        }

        List<StorageUnitSnapshot.Unit> snapshots;
        this.activeUnits.clear();

        if (grid == null) {
            snapshots = List.of();
        } else {
            List<StorageUnitScanner.DiscoveredUnit> discovered = StorageUnitScanner.discover(grid);
            Set<IGridNode> aliveNodes = Collections.newSetFromMap(new IdentityHashMap<>());
            for (var unit : discovered) {
                aliveNodes.add(unit.node);
            }
            this.nodeIds.keySet().retainAll(aliveNodes);

            snapshots = new ArrayList<>(discovered.size());
            int remainingBudget = StorageUnitScanner.MAX_TOTAL_ENTRIES;
            for (var unit : discovered) {
                int id = this.nodeIds.computeIfAbsent(unit.node, ignored -> this.nextUnitId++);
                this.activeUnits.put(id, unit);
                boolean collapsed = this.collapsedIds.contains(id);
                boolean includeEntries = !collapsed || this.searchActive;
                var snap = unit.toSnapshot(id, collapsed, includeEntries, remainingBudget);
                remainingBudget -= snap.entries().size();
                snapshots.add(snap);
            }
        }

        if (!snapshots.equals(this.lastSentUnits)) {
            this.lastSentUnits = snapshots;
            MonitorNetNetwork.sendUnitsToPlayer(player, new StorageUnitsPacket(snapshots));
        }
    }

    // ------------------------------------------------------------------
    // 玩家背包 Shift+点击快捷存入（视角元件优先进 VIEW_CELL 槽；普通物品仅在唯一展开栏时定向存入）
    // ------------------------------------------------------------------

    @Override
    protected int transferStackToMenu(ItemStack input) {
        IGrid grid = getGrid();
        if (grid == null || input.isEmpty()) {
            return super.transferStackToMenu(input);
        }
        // 若有空余视角元件槽且点的是视角元件，交回 AEBaseMenu 的标准槽位移动逻辑插入视角元件槽
        if (!this.viewCellSlots.isEmpty()) {
            for (RestrictedInputSlot vcSlot : this.viewCellSlots) {
                if (!vcSlot.hasItem() && vcSlot.mayPlace(input)) {
                    return 0;
                }
            }
        }
        var targetUnit = findSoleExpandedUnit();
        if (targetUnit == null) {
            return 0;
        }
        AEItemKey key = AEItemKey.of(input);
        if (key == null) {
            return 0;
        }
        IEnergyService energy = grid.getEnergyService();
        long inserted = StorageHelper.poweredInsert(
                energy, targetUnit.storage(), key, input.getCount(), getActionSource());
        if (inserted > 0L) {
            this.dirtyImmediate = true;
        }
        return Ints.saturatedCast(inserted);
    }

    // ------------------------------------------------------------------
    // 服务端交互处理
    // ------------------------------------------------------------------

    public void handleUnitAction(ServerPlayer player, StorageUnitActionPacket packet) {
        byte action = packet.action();
        int unitId = packet.unitId();

        if (action == StorageUnitActionPacket.ACTION_TOGGLE_COLLAPSE) {
            if (unitId == -1) {
                this.collapsedIds.addAll(this.activeUnits.keySet());
            } else if (unitId == -2) {
                this.collapsedIds.clear();
            } else if (!this.collapsedIds.remove(unitId)) {
                this.collapsedIds.add(unitId);
            }
            this.dirtyImmediate = true;
            broadcastChanges();
            return;
        }

        if (action == StorageUnitActionPacket.ACTION_SET_SEARCH_ACTIVE) {
            boolean active = unitId != 0;
            if (this.searchActive != active) {
                this.searchActive = active;
                this.dirtyImmediate = true;
                broadcastChanges();
            }
            return;
        }

        if (action == StorageUnitActionPacket.ACTION_LOCATE) {
            var unit = this.activeUnits.get(unitId);
            if (unit != null && unit.hasPos) {
                MonitorNetNetwork.sendToPlayer(player,
                        TerminalRowsPacket.highlight(unitId, unit.pos, unit.dimension, LOCATE_HIGHLIGHT_TICKS));
            }
            return;
        }

        if (action == StorageUnitActionPacket.ACTION_OPEN_UNIT_UI) {
            var unit = this.activeUnits.get(unitId);
            MenuHostLocator returnLocator = this.getLocator();
            if (unit != null && returnLocator != null) {
                RemoteReturnTracker.remember(player, returnMenuType(), returnLocator);
                boolean opened = unit.openRemoteUi(player);
                if (!opened || player.containerMenu == this) {
                    RemoteReturnTracker.clear(player);
                }
            }
            return;
        }

        if (action == StorageUnitActionPacket.ACTION_SET_PRIORITY) {
            var unit = this.activeUnits.get(unitId);
            if (unit != null && unit.setPriority(packet.arg())) {
                this.dirtyImmediate = true;
                broadcastChanges();
            }
            return;
        }

        IGrid grid = getGrid();
        if (grid == null) {
            return;
        }
        IEnergyService energy = grid.getEnergyService();
        MEStorage networkStorage = grid.getStorageService().getInventory();
        var targetUnit = this.activeUnits.get(unitId);
        AEKey clickedKey = packet.key();

        switch (action) {
            case StorageUnitActionPacket.ACTION_CREATIVE_CLONE -> {
                if (player.getAbilities().instabuild && clickedKey instanceof AEItemKey itemKey) {
                    ItemStack clone = itemKey.toStack(itemKey.getMaxStackSize());
                    setCarried(clone);
                }
            }
            case StorageUnitActionPacket.ACTION_EMPTY_CONTAINER -> {
                var insertTarget = resolveInsertTarget(unitId);
                if (insertTarget != null) {
                    handleEmptyHeldItem(
                            (what, amount, mode) -> StorageHelper.poweredInsert(
                                    energy, insertTarget.storage(), what, amount, getActionSource(), mode),
                            false);
                }
            }
            case StorageUnitActionPacket.ACTION_EMPTY_CONTAINER_ALL -> {
                var insertTarget = resolveInsertTarget(unitId);
                if (insertTarget != null) {
                    handleEmptyHeldItem(
                            (what, amount, mode) -> StorageHelper.poweredInsert(
                                    energy, insertTarget.storage(), what, amount, getActionSource(), mode),
                            true);
                }
            }
            case StorageUnitActionPacket.ACTION_FILL_CONTAINER,
                 StorageUnitActionPacket.ACTION_FILL_CONTAINER_ALL -> {
                if (clickedKey != null && targetUnit != null) {
                    boolean fillAll = action == StorageUnitActionPacket.ACTION_FILL_CONTAINER_ALL;
                    tryFillContainerFromUnit(player, energy, networkStorage, targetUnit.storage(), clickedKey, fillAll);
                }
            }
            case StorageUnitActionPacket.ACTION_INSERT_SINGLE -> {
                var insertTarget = resolveInsertTarget(unitId);
                if (insertTarget != null) {
                    depositCarriedToUnit(energy, insertTarget.storage(), true);
                }
            }
            case StorageUnitActionPacket.ACTION_LEFT_CLICK -> {
                if (!getCarried().isEmpty()) {
                    var insertTarget = resolveInsertTarget(unitId);
                    if (insertTarget != null) {
                        depositCarriedToUnit(energy, insertTarget.storage(), false);
                    }
                } else if (targetUnit != null && clickedKey instanceof AEItemKey itemKey) {
                    long extracted = StorageHelper.poweredExtraction(
                            energy, targetUnit.storage(), itemKey, itemKey.getMaxStackSize(), getActionSource());
                    if (extracted > 0L) {
                        setCarried(itemKey.toStack((int) extracted));
                    }
                } else if (targetUnit != null && clickedKey != null) {
                    tryFillContainerFromUnit(player, energy, networkStorage, targetUnit.storage(), clickedKey, false);
                }
            }
            case StorageUnitActionPacket.ACTION_RIGHT_CLICK -> {
                if (!getCarried().isEmpty()) {
                    var insertTarget = resolveInsertTarget(unitId);
                    if (insertTarget != null) {
                        depositCarriedToUnit(energy, insertTarget.storage(), true);
                    }
                } else if (targetUnit != null && clickedKey instanceof AEItemKey itemKey) {
                    long available = targetUnit.storage().extract(
                            itemKey, itemKey.getMaxStackSize(), Actionable.SIMULATE, getActionSource());
                    if (available > 0L) {
                        long half = (available + 1L) >> 1;
                        long extracted = StorageHelper.poweredExtraction(
                                energy, targetUnit.storage(), itemKey, half, getActionSource());
                        if (extracted > 0L) {
                            setCarried(itemKey.toStack((int) extracted));
                        }
                    }
                }
            }
            case StorageUnitActionPacket.ACTION_PICKUP_SINGLE -> {
                if (targetUnit != null && clickedKey instanceof AEItemKey itemKey) {
                    ItemStack carried = getCarried();
                    if (!carried.isEmpty()
                            && (carried.getCount() >= carried.getMaxStackSize() || !itemKey.matches(carried))) {
                        return;
                    }
                    long extracted = StorageHelper.poweredExtraction(
                            energy, targetUnit.storage(), itemKey, 1L, getActionSource());
                    if (extracted > 0L) {
                        if (carried.isEmpty()) {
                            setCarried(itemKey.toStack(1));
                        } else {
                            carried.grow(1);
                        }
                    }
                }
            }
            case StorageUnitActionPacket.ACTION_SHIFT_LEFT -> {
                if (targetUnit != null && clickedKey instanceof AEItemKey itemKey) {
                    moveOneStackToPlayer(energy, targetUnit.storage(), itemKey);
                } else if (targetUnit != null && clickedKey != null) {
                    tryFillContainerFromUnit(player, energy, networkStorage, targetUnit.storage(), clickedKey, true);
                }
            }
            default -> {
            }
        }

        this.dirtyImmediate = true;
        broadcastChanges();
    }

    @Nullable
    private StorageUnitScanner.DiscoveredUnit resolveInsertTarget(int requestedUnitId) {
        if (requestedUnitId <= 0) {
            return null;
        }
        var unit = this.activeUnits.get(requestedUnitId);
        if (unit == null) {
            return null;
        }
        if (!this.searchActive && this.collapsedIds.contains(requestedUnitId)) {
            return null;
        }
        return unit;
    }

    @Nullable
    private StorageUnitScanner.DiscoveredUnit findSoleExpandedUnit() {
        StorageUnitScanner.DiscoveredUnit sole = null;
        for (var entry : this.activeUnits.entrySet()) {
            if (!this.collapsedIds.contains(entry.getKey())) {
                if (sole != null) {
                    return null;
                }
                sole = entry.getValue();
            }
        }
        return sole;
    }

    private void depositCarriedToUnit(IEnergyService energy, MEStorage unitStorage, boolean singleItem) {
        ItemStack held = getCarried();
        AEItemKey what = AEItemKey.of(held);
        if (what == null) {
            return;
        }
        int amount = singleItem ? 1 : held.getCount();
        long inserted = StorageHelper.poweredInsert(energy, unitStorage, what, amount, getActionSource());
        if (inserted > 0L) {
            setCarried(Platform.getInsertionRemainder(held, inserted));
        }
    }

    private void moveOneStackToPlayer(IEnergyService energy, MEStorage unitStorage, AEItemKey what) {
        long simulated = unitStorage.extract(what, what.getMaxStackSize(), Actionable.SIMULATE, getActionSource());
        if (simulated <= 0L) {
            return;
        }

        List<Slot> destinations = new ArrayList<>();
        destinations.addAll(getSlots(SlotSemantics.PLAYER_HOTBAR));
        destinations.addAll(getSlots(SlotSemantics.PLAYER_INVENTORY));

        int remaining = (int) simulated;
        for (int pass = 0; pass < 2 && remaining > 0; pass++) {
            for (Slot slot : destinations) {
                if (remaining <= 0) {
                    break;
                }
                ItemStack existing = slot.getItem();
                if (pass == 0) {
                    if (existing.isEmpty() || !what.matches(existing)) {
                        continue;
                    }
                    int limit = Math.min(slot.getMaxStackSize(existing), existing.getMaxStackSize());
                    int space = limit - existing.getCount();
                    if (space <= 0) {
                        continue;
                    }
                    int toPull = Math.min(remaining, space);
                    long extracted = StorageHelper.poweredExtraction(
                            energy, unitStorage, what, toPull, getActionSource());
                    if (extracted <= 0L) {
                        return;
                    }
                    slot.setByPlayer(existing.copyWithCount(existing.getCount() + (int) extracted));
                    remaining -= (int) extracted;
                } else if (existing.isEmpty() && slot.mayPlace(what.toStack())) {
                    int limit = Math.min(slot.getMaxStackSize(), what.getMaxStackSize());
                    int toPull = Math.min(remaining, limit);
                    long extracted = StorageHelper.poweredExtraction(
                            energy, unitStorage, what, toPull, getActionSource());
                    if (extracted <= 0L) {
                        return;
                    }
                    slot.setByPlayer(what.toStack((int) extracted));
                    remaining -= (int) extracted;
                }
            }
        }
    }

    private void tryFillContainerFromUnit(ServerPlayer player, IEnergyService energy, MEStorage networkStorage,
            MEStorage unitStorage, AEKey clickedKey, boolean fillAll) {
        boolean grabbedEmptyBucket = false;
        if (getCarried().isEmpty()
                && clickedKey instanceof AEFluidKey fluidKey
                && fluidKey.getFluid().getBucket() != Items.AIR
                && networkStorage.extract(AEItemKey.of(Items.BUCKET), 1L, Actionable.MODULATE, getActionSource()) >= 1L) {
            setCarried(Items.BUCKET.getDefaultInstance());
            grabbedEmptyBucket = true;
        }

        Item carriedBefore = getCarried().getItem();
        handleFillingHeldItem(
                (amount, mode) -> StorageHelper.poweredExtraction(
                        energy, unitStorage, clickedKey, amount, getActionSource(), mode),
                clickedKey,
                fillAll);

        if (grabbedEmptyBucket && getCarried().is(Items.BUCKET)) {
            long inserted = networkStorage.insert(
                    AEItemKey.of(getCarried()), getCarried().getCount(), Actionable.MODULATE, getActionSource());
            ItemStack remainder = getCarried().copy();
            remainder.shrink(Ints.saturatedCast(inserted));
            setCarried(remainder);
        }

        if (fillAll && !getCarried().is(carriedBefore) && player.addItem(getCarried())) {
            setCarried(ItemStack.EMPTY);
        }
    }

    // ------------------------------------------------------------------
    // 设置与客户端数据同步
    // ------------------------------------------------------------------

    private void setTerminalStyle(Integer styleOrdinal) {
        int value = styleOrdinal == null ? TerminalSettingsNbt.DEFAULT_STYLE : styleOrdinal;
        this.settingsHost.setTerminalStyle(value);
        this.terminalStyle = this.settingsHost.getTerminalStyle();
    }

    private void setSortOrder(Integer sortOrdinal) {
        int value = sortOrdinal == null ? 0 : sortOrdinal;
        this.settingsHost.setSortOrder(value);
        this.sortOrder = this.settingsHost.getSortOrder();
    }

    private void setSortDir(Integer sortDirOrdinal) {
        int value = sortDirOrdinal == null ? 0 : sortDirOrdinal;
        this.settingsHost.setSortDir(value);
        this.sortDir = this.settingsHost.getSortDir();
    }

    private void setUnitSortOrder(Integer unitSortOrdinal) {
        int value = unitSortOrdinal == null ? 0 : unitSortOrdinal;
        this.settingsHost.setUnitSortOrder(value);
        this.unitSortOrder = this.settingsHost.getUnitSortOrder();
    }

    public void sendSetTerminalStyle(int styleOrdinal) {
        sendClientAction("setTerminalStyle", styleOrdinal);
    }

    public void sendSetSortOrder(int sortOrdinal) {
        sendClientAction("setSortOrder", sortOrdinal);
    }

    public void sendSetSortDir(int sortDirOrdinal) {
        sendClientAction("setSortDir", sortDirOrdinal);
    }

    public void sendSetUnitSortOrder(int unitSortOrdinal) {
        sendClientAction("setUnitSortOrder", unitSortOrdinal);
    }

    @Override
    public KeyTypeSelection getServerKeyTypeSelection() {
        return this.settingsHost.getKeyTypeSelection();
    }

    @Override
    public KeyTypeSelectionMenu.SyncedKeyTypes getClientKeyTypeSelection() {
        return this.searchKeyTypes;
    }

    private static KeyTypeSelectionMenu.SyncedKeyTypes defaultAllKeyTypes() {
        Map<AEKeyType, Boolean> map = new LinkedHashMap<>();
        for (AEKeyType keyType : AEKeyTypes.getAll()) {
            map.put(keyType, Boolean.TRUE);
        }
        return new KeyTypeSelectionMenu.SyncedKeyTypes(map);
    }

    public void applyUnitsPacket(StorageUnitsPacket message) {
        this.clientUnits = message.units();
        this.clientRevision++;
    }

    public List<StorageUnitSnapshot.Unit> getClientUnits() {
        return this.clientUnits;
    }

    public int getClientRevision() {
        return this.clientRevision;
    }

    protected MenuType<?> returnMenuType() {
        return TYPE;
    }

    @Nullable
    private IGrid getGrid() {
        IActionHost actionHost = getActionHost();
        if (actionHost != null) {
            IGridNode node = actionHost.getActionableNode();
            if (node != null && node.isActive()) {
                return node.getGrid();
            }
        }
        return null;
    }
}
