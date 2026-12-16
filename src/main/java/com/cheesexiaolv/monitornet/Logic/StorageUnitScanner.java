package com.cheesexiaolv.monitornet.Logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.network.StorageUnitSnapshot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import appeng.api.config.Actionable;
import appeng.api.implementations.blockentities.IChestOrDrive;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.api.storage.MEStorage;
import appeng.api.storage.cells.CellState;
import appeng.block.AEBaseEntityBlock;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.blockentity.storage.MEChestBlockEntity;
import appeng.helpers.IPriorityHost;
import appeng.parts.AEBasePart;
import appeng.parts.storagebus.StorageBusPart;

/**
 * 枚举 ME 网络上的所有「存储单元」（{@link IStorageProvider} 宿主：驱动器、ME 箱子、存储总线、
 * EAE 扩展驱动器、多方块存储控制器等）。
 *
 * <p>刻意停在 {@link IStorageProvider} + {@link MEStorage} 抽象层，<b>绝不直接拆解内部元件物品或读元件 NBT</b>：
 * <ul>
 *   <li>规避高版本各类无限盘、大宗盘、末影盘、NeoECO 多方块存储等非标元件实现差异；</li>
 *   <li>纯只读调用 {@link IStorageProvider#mountInventories(IStorageMounts)} 与
 *       {@link MEStorage#getAvailableStacks(KeyCounter)}，不触发区块加载、不改写 NBT；</li>
 *   <li>远程打开原生配置 UI 仅对 AE2 原生及标准 AE2 体系存储单元开放（{@link AEBaseMenu#stillValid}
 *       无 8 格距离限制），NeoECO 等第三方特殊多方块存储不强开方块 UI，避免距离校验闪退或子方块误触。</li>
 * </ul>
 */
public final class StorageUnitScanner {

    /** 单个存储单元单次下发的最大不同资源种数（防巨型外部容器撑爆网络包）。 */
    public static final int MAX_ENTRIES_PER_UNIT = 512;
    /** 整个快照包的最大总条目数上限。 */
    public static final int MAX_TOTAL_ENTRIES = 2048;

    private static final Comparator<DiscoveredUnit> UNIT_ORDER = Comparator
            .comparingInt((DiscoveredUnit u) -> -u.priority)
            .thenComparing(u -> u.title, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(u -> u.dimension)
            .thenComparingInt(u -> u.pos.getX())
            .thenComparingInt(u -> u.pos.getY())
            .thenComparingInt(u -> u.pos.getZ());

    private StorageUnitScanner() {
    }

    /** 服务端持有的活体存储单元（供定向存取、世界定位及远程打开配置/修改优先级使用）。 */
    public static final class DiscoveredUnit {
        public final IGridNode node;
        public final Object owner;
        @Nullable
        public final BlockEntity blockEntity;
        @Nullable
        public final AEKey icon;
        public final String title;
        public final BlockPos pos;
        public final String dimension;
        public final boolean hasPos;
        public final int priority;
        public final int usedSlots;
        public final int totalSlots;
        public final int fullnessState;
        public final boolean canOpenUi;
        public final boolean canEditPriority;
        private final List<MEStorage> storages;
        private final MEStorage compositeView;

        DiscoveredUnit(IGridNode node, Object owner, @Nullable BlockEntity blockEntity,
                @Nullable AEKey icon, String title, BlockPos pos, String dimension,
                boolean hasPos, int priority, int usedSlots, int totalSlots, int fullnessState,
                boolean canOpenUi, boolean canEditPriority, List<MEStorage> storages) {
            this.node = node;
            this.owner = owner;
            this.blockEntity = blockEntity;
            this.icon = icon;
            this.title = title;
            this.pos = pos;
            this.dimension = dimension;
            this.hasPos = hasPos;
            this.priority = priority;
            this.usedSlots = usedSlots;
            this.totalSlots = totalSlots;
            this.fullnessState = fullnessState;
            this.canOpenUi = canOpenUi;
            this.canEditPriority = canEditPriority;
            this.storages = storages;
            this.compositeView = new UnitCompositeStorage(storages, Component.literal(title));
        }

        /** 该存储单元对应的复合 {@link MEStorage} 视图（仅封装已挂载实例，遵守原权限与电力扣减）。 */
        public MEStorage storage() {
            return this.compositeView;
        }

        /**
         * 远程打开 AE2 原生 / AE2 体系存储单元的配置界面。
         *
         * <p>要求目标方块处于玩家同维度且位于该客户端已追踪区块内（{@code MenuTypeBuilder} 在客户端通过
         * {@code BlockEntityLocator}/{@code PartLocator} 定位宿主，客户端未加载区块时会抛异常关菜单）。
         */
        public boolean openRemoteUi(ServerPlayer player) {
            if (!this.canOpenUi || this.blockEntity == null || this.blockEntity.isRemoved()) {
                return false;
            }
            if (this.blockEntity.getLevel() != player.level()) {
                return false;
            }
            BlockPos targetPos = this.blockEntity.getBlockPos();
            if (!player.getChunkTrackingView().contains(new ChunkPos(targetPos))) {
                return false;
            }
            try {
                if (this.owner instanceof DriveBlockEntity drive) {
                    drive.openMenu(player);
                    return true;
                }
                if (this.owner instanceof MEChestBlockEntity chest) {
                    chest.openCellInventoryMenu(player);
                    return true;
                }
                if (this.owner instanceof AEBasePart part) {
                    return part.onUseWithoutItem(player, Vec3.atCenterOf(targetPos));
                }
                if (this.owner instanceof AEBaseBlockEntity) {
                    var hit = new BlockHitResult(Vec3.atCenterOf(targetPos), Direction.NORTH, targetPos, false);
                    return this.blockEntity.getBlockState()
                            .useWithoutItem(player.level(), player, hit)
                            .consumesAction();
                }
            } catch (RuntimeException ignored) {
                return false;
            }
            return false;
        }

        /** 远程修改该存储单元的优先级。 */
        public boolean setPriority(int newPriority) {
            if (this.owner instanceof IPriorityHost prioHost) {
                prioHost.setPriority(newPriority);
                return true;
            }
            return false;
        }

        public StorageUnitSnapshot.Unit toSnapshot(int unitId, boolean collapsed, boolean includeEntries,
                int remainingBudget) {
            KeyCounter counter = new KeyCounter();
            for (MEStorage storage : this.storages) {
                storage.getAvailableStacks(counter);
            }
            counter.removeEmptySubmaps();

            int totalTypes = 0;
            for (var ignored : counter) {
                totalTypes++;
            }

            if (!includeEntries || remainingBudget <= 0 || totalTypes == 0) {
                boolean truncated = includeEntries && totalTypes > 0 && remainingBudget <= 0;
                return new StorageUnitSnapshot.Unit(
                        unitId, this.icon, this.title, this.pos, this.dimension, this.hasPos,
                        this.priority, this.usedSlots, this.totalSlots, this.fullnessState,
                        totalTypes, collapsed, truncated, this.canOpenUi, this.canEditPriority, List.of());
            }

            int cap = Math.min(MAX_ENTRIES_PER_UNIT, remainingBudget);
            List<StorageUnitSnapshot.Entry> all = new ArrayList<>(totalTypes);
            for (var entry : counter) {
                long amount = entry.getLongValue();
                if (amount > 0L) {
                    all.add(new StorageUnitSnapshot.Entry(entry.getKey(), amount));
                }
            }
            // 先按数量降序排好，截断时优先保留大宗主力物资
            all.sort((a, b) -> Long.compare(b.amount(), a.amount()));
            boolean truncated = all.size() > cap;
            List<StorageUnitSnapshot.Entry> sliced = truncated ? List.copyOf(all.subList(0, cap)) : List.copyOf(all);

            return new StorageUnitSnapshot.Unit(
                    unitId, this.icon, this.title, this.pos, this.dimension, this.hasPos,
                    this.priority, this.usedSlots, this.totalSlots, this.fullnessState,
                    all.size(), collapsed, truncated, this.canOpenUi, this.canEditPriority, sliced);
        }
    }

    /** 枚举网络中当前所有在线且实际挂载了存储的单元，按「优先级降序 → 名称 → 坐标」稳定排序。 */
    public static List<DiscoveredUnit> discover(IGrid grid) {
        List<DiscoveredUnit> result = new ArrayList<>();
        for (IGridNode node : grid.getNodes()) {
            if (!node.isActive() || !node.isOnline()) {
                continue;
            }
            IStorageProvider provider = node.getService(IStorageProvider.class);
            if (provider == null) {
                continue;
            }

            MountCollector collector = new MountCollector();
            try {
                provider.mountInventories(collector);
            } catch (RuntimeException ignored) {
                continue;
            }

            Object owner = node.getOwner();
            boolean isDriveOrChest = owner instanceof IChestOrDrive;
            if (collector.storages.isEmpty() && !isDriveOrChest) {
                continue;
            }

            AEKey icon = node.getVisualRepresentation();
            BlockEntity be = resolveBlockEntity(owner);
            boolean hasPos = be != null;
            BlockPos pos = hasPos ? be.getBlockPos() : BlockPos.ZERO;
            Level level = hasPos ? be.getLevel() : null;
            String dimension = level != null ? level.dimension().location().toString() : "";

            boolean canEditPriority = owner instanceof IPriorityHost;
            int priority = owner instanceof IPriorityHost prioHost
                    ? prioHost.getPriority()
                    : collector.highestPriority;

            boolean canOpenUi = isSafeAe2StorageUnitUi(owner, be);
            String title = resolveTitle(owner, icon);
            int usedSlots = collector.storages.size();
            int totalSlots = 0;
            int fullnessState = -1;

            if (owner instanceof IChestOrDrive drive) {
                totalSlots = drive.getCellCount();
                usedSlots = 0;
                fullnessState = 0;
                for (int s = 0; s < totalSlots; s++) {
                    CellState state = drive.getCellStatus(s);
                    if (state != CellState.ABSENT) {
                        usedSlots++;
                        if (state == CellState.FULL) {
                            fullnessState = Math.max(fullnessState, 2);
                        } else if (state == CellState.TYPES_FULL) {
                            fullnessState = Math.max(fullnessState, 1);
                        }
                    }
                }
            }

            result.add(new DiscoveredUnit(
                    node, owner, be, icon, title, pos, dimension, hasPos,
                    priority, usedSlots, totalSlots, fullnessState,
                    canOpenUi, canEditPriority, List.copyOf(collector.storages)));
        }

        result.sort(UNIT_ORDER);
        return result;
    }

    /**
     * 仅对 AE2 原生及标准 AE2 体系（{@code AEBasePart} / 不实现原版 {@code Container} 距离限制的
     * {@code AEBaseEntityBlock}）存储单元放行远程打开 UI；NeoECO 等第三方特殊多方块存储返回 {@code false}。
     */
    private static boolean isSafeAe2StorageUnitUi(Object owner, @Nullable BlockEntity be) {
        if (be == null || be.getLevel() == null || be.isRemoved()) {
            return false;
        }
        if (owner instanceof DriveBlockEntity || owner instanceof MEChestBlockEntity || owner instanceof AEBasePart) {
            return true;
        }
        return owner instanceof AEBaseBlockEntity
                && !(owner instanceof Container)
                && be.getBlockState().getBlock() instanceof AEBaseEntityBlock<?>;
    }

    @Nullable
    private static BlockEntity resolveBlockEntity(Object owner) {
        if (owner instanceof BlockEntity be) {
            return be;
        }
        if (owner instanceof AEBasePart part) {
            return part.getBlockEntity();
        }
        return null;
    }

    private static String resolveTitle(Object owner, @Nullable AEKey icon) {
        Component customName = null;
        if (owner instanceof AEBasePart basePart && basePart.hasCustomName()) {
            customName = basePart.getCustomName();
        } else if (owner instanceof Nameable nameable && nameable.hasCustomName()) {
            customName = nameable.getCustomName();
        }

        String base;
        if (customName != null) {
            base = customName.getString();
        } else if (icon != null) {
            base = icon.getDisplayName().getString();
        } else {
            base = owner.getClass().getSimpleName();
        }

        if (owner instanceof StorageBusPart storageBus) {
            Component connected = storageBus.getConnectedToDescription();
            if (connected != null) {
                String target = connected.getString();
                if (!target.isEmpty() && !target.equals(base)) {
                    return base + " · " + target;
                }
            }
        }
        return base;
    }

    private static final class MountCollector implements IStorageMounts {
        final Set<MEStorage> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        final List<MEStorage> storages = new ArrayList<>(4);
        int highestPriority = Integer.MIN_VALUE;

        @Override
        public void mount(MEStorage inventory, int priority) {
            if (inventory != null && this.seen.add(inventory)) {
                this.storages.add(inventory);
                if (this.storages.size() == 1 || priority > this.highestPriority) {
                    this.highestPriority = priority;
                }
            }
        }
    }

    /** 面向单个存储单元的复合存储包装（定向取物与定向存入均仅作用于该单元挂载的存储，不溢出至其他单元）。 */
    private static final class UnitCompositeStorage implements MEStorage {
        private final List<MEStorage> delegates;
        private final Component description;

        UnitCompositeStorage(List<MEStorage> delegates, Component description) {
            this.delegates = delegates;
            this.description = description;
        }

        @Override
        public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
            long extracted = 0L;
            for (MEStorage delegate : this.delegates) {
                if (extracted >= amount) {
                    break;
                }
                extracted += delegate.extract(what, amount - extracted, mode, source);
            }
            return extracted;
        }

        @Override
        public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
            long inserted = 0L;
            for (MEStorage delegate : this.delegates) {
                if (inserted >= amount) {
                    break;
                }
                inserted += delegate.insert(what, amount - inserted, mode, source);
            }
            return inserted;
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            for (MEStorage delegate : this.delegates) {
                delegate.getAvailableStacks(out);
            }
        }

        @Override
        public Component getDescription() {
            return this.description;
        }
    }
}
