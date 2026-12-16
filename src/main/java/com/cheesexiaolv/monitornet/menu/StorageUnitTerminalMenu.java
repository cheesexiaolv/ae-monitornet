package com.cheesexiaolv.monitornet.menu;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.Logic.StorageUnitScanner;
import com.cheesexiaolv.monitornet.Logic.TerminalSettingsNbt;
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
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionHost;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.util.Platform;

/**
 * ME 存储单元终端的服务端菜单。
 *
 * <ul>
 *   <li>按网络中的 {@code IStorageProvider} 节点枚举存储单元，分配稳定 {@code unitId} 并按需同步内容；</li>
 *   <li><b>取物</b>：直接针对被点击的存储单元已挂载 {@link MEStorage} 执行 {@link StorageHelper#poweredExtraction}
 *       （扣网络电、守该单元读写权限，点哪个单元就从哪个单元扣减）；</li>
 *   <li><b>存物 / Shift 快捷存入</b>：仅允许定向存入已展开的目标存储单元，调用该单元的
 *       {@link StorageHelper#poweredInsert}；目标单元存满或拒收时直接不存入，绝不自动转移至其他单元；</li>
 *   <li>支持手持桶/流体罐装取流体或向目标单元倾倒流体（复用 {@link AEBaseMenu#handleFillingHeldItem} /
 *       {@link AEBaseMenu#handleEmptyHeldItem}）。</li>
 * </ul>
 */
public class StorageUnitTerminalMenu extends AEBaseMenu {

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

    private final StorageUnitTerminalPart part;

    // ---- 服务端状态 ----
    private final Map<IGridNode, Integer> nodeIds = new IdentityHashMap<>();
    private final Map<Integer, StorageUnitScanner.DiscoveredUnit> activeUnits = new java.util.HashMap<>();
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
        super(TYPE, id, playerInventory, part);
        this.part = part;

        createPlayerInventorySlots(playerInventory);

        registerClientAction("setTerminalStyle", Integer.class, this::setTerminalStyle);
        registerClientAction("setSortOrder", Integer.class, this::setSortOrder);

        this.terminalStyle = part.getTerminalStyle();
        this.sortOrder = part.getSortOrder();
    }

    @Override
    public void broadcastChanges() {
        if (isClientSide()) {
            return;
        }

        IGrid grid = getGrid();
        this.networkAvailable = grid != null;

        if (this.dirtyImmediate || ++this.scanCooldown >= SCAN_INTERVAL_TICKS) {
            this.dirtyImmediate = false;
            this.scanCooldown = 0;
            refreshAndPush(grid);
        }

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
            Set<IGridNode> aliveNodes = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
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
    // 玩家背包 Shift+点击快捷存入（仅当恰好只有一个存储单元展开时定向存入该单元）
    // ------------------------------------------------------------------

    @Override
    protected int transferStackToMenu(ItemStack input) {
        IGrid grid = getGrid();
        if (grid == null || input.isEmpty()) {
            return super.transferStackToMenu(input);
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

        // 第一轮先叠进已有同类物品槽，第二轮再进空槽（与原版 Shift 取物体验一致）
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
        this.part.setTerminalStyle(value);
        this.terminalStyle = this.part.getTerminalStyle();
    }

    private void setSortOrder(Integer sortOrdinal) {
        int value = sortOrdinal == null ? 0 : sortOrdinal;
        this.part.setSortOrder(value);
        this.sortOrder = this.part.getSortOrder();
    }

    public void sendSetTerminalStyle(int styleOrdinal) {
        sendClientAction("setTerminalStyle", styleOrdinal);
    }

    public void sendSetSortOrder(int sortOrdinal) {
        sendClientAction("setSortOrder", sortOrdinal);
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
