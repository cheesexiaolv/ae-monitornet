package com.cheesexiaolv.monitornet.Parts;

import com.cheesexiaolv.monitornet.AeMonitorNet;
import com.cheesexiaolv.monitornet.menu.PrototypeCameraMenu;

import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.parts.IPartModel;
import appeng.api.util.AECableType;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.AEBasePart;
import appeng.parts.PartModel;

/**
 * 试作型 ME 摄像头（线缆部件）。
 *
 * <p>在开启且 ME 网络供电时实时读取面朝方向的画面，右键可在 GUI 中查看实时图像并切换开关。
 * 对外保留 {@link #isCameraEnabled()}、{@link #isCameraOnline()}、{@link #getFacingDirection()} 与
 * {@link #getCameraLensPos()}，供后续摄像头监控终端枚举与拉流使用。
 */
public class PrototypeCameraPart extends AEBasePart {

    public static final double IDLE_POWER_ON = 1.0;
    public static final double IDLE_POWER_OFF = 0.0;
    public static final int MIN_FOV = 30;
    public static final int MAX_FOV = 110;
    public static final int DEFAULT_FOV = 70;

    private static final String TAG_ENABLED = "ae_monitornetCameraEnabled";
    private static final String TAG_FOV = "ae_monitornetCameraFov";
    private static final String TAG_GLOW = "ae_monitornetCameraGlow";
    private static final String TAG_NIGHT_VISION = "ae_monitornetCameraNightVision";
    private static final String TAG_PANORAMIC = "ae_monitornetCameraPanoramic";

    public static final ResourceLocation MODEL_OFF =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "part/prototype_camera_off");
    public static final ResourceLocation MODEL_STANDBY =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "part/prototype_camera_standby");
    public static final ResourceLocation MODEL_ON =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "part/prototype_camera_on");

    public static final IPartModel MODELS_OFF = new PartModel(MODEL_OFF);
    public static final IPartModel MODELS_STANDBY = new PartModel(MODEL_STANDBY);
    public static final IPartModel MODELS_ON = new PartModel(MODEL_ON);

    private boolean cameraEnabled = true;
    private int cameraFov = DEFAULT_FOV;
    private boolean glowEnabled;
    private boolean nightVisionEnabled;
    private boolean panoramicEnabled;

    public PrototypeCameraPart(IPartItem<?> partItem) {
        super(partItem);
        getMainNode().setIdlePowerUsage(IDLE_POWER_ON);
    }

    @Override
    protected boolean shouldSendPowerStateToClient() {
        return true;
    }

    public boolean isCameraEnabled() {
        return this.cameraEnabled;
    }

    public void setCameraEnabled(boolean enabled) {
        if (this.cameraEnabled == enabled) {
            return;
        }
        this.cameraEnabled = enabled;
        getMainNode().setIdlePowerUsage(enabled ? IDLE_POWER_ON : IDLE_POWER_OFF);
        if (getHost() != null) {
            getHost().markForSave();
            getHost().markForUpdate();
        }
    }

    public boolean isCameraOnline() {
        return isPowered() && this.cameraEnabled;
    }

    public int getCameraFov() {
        return this.cameraFov;
    }

    public void setCameraFov(int fov) {
        int clamped = Math.max(MIN_FOV, Math.min(MAX_FOV, fov));
        if (this.cameraFov == clamped) {
            return;
        }
        this.cameraFov = clamped;
        markChanged();
    }

    public boolean isGlowEnabled() {
        return this.glowEnabled;
    }

    public void setGlowEnabled(boolean enabled) {
        if (this.glowEnabled == enabled) {
            return;
        }
        this.glowEnabled = enabled;
        markChanged();
    }

    public boolean isNightVisionEnabled() {
        return this.nightVisionEnabled;
    }

    public void setNightVisionEnabled(boolean enabled) {
        if (this.nightVisionEnabled == enabled) {
            return;
        }
        this.nightVisionEnabled = enabled;
        markChanged();
    }

    public boolean isPanoramicEnabled() {
        return this.panoramicEnabled;
    }

    public void setPanoramicEnabled(boolean enabled) {
        if (this.panoramicEnabled == enabled) {
            return;
        }
        this.panoramicEnabled = enabled;
        markChanged();
    }

    private void markChanged() {
        if (getHost() != null) {
            getHost().markForSave();
        }
    }

    public Direction getFacingDirection() {
        Direction side = getSide();
        return side != null ? side : Direction.NORTH;
    }

    /** 镜头在世界坐标系中的采样原点（位于部件前端外壳之外少许，避免裁剪到自身模型）。 */
    public Vec3 getCameraLensPos() {
        if (getBlockEntity() == null) {
            return Vec3.ZERO;
        }
        Direction dir = getFacingDirection();
        return Vec3.atCenterOf(getBlockEntity().getBlockPos())
                .add(dir.getStepX() * 0.48, dir.getStepY() * 0.48, dir.getStepZ() * 0.48);
    }

    @Override
    public boolean onUseItemOn(ItemStack heldItem, Player player, InteractionHand hand, Vec3 pos) {
        if (super.onUseItemOn(heldItem, player, hand, pos)) {
            return true;
        }
        return openMenu(player);
    }

    @Override
    public boolean onUseWithoutItem(Player player, Vec3 pos) {
        return openMenu(player);
    }

    private boolean openMenu(Player player) {
        if (!isClientSide()) {
            MenuOpener.open(PrototypeCameraMenu.TYPE, player, MenuLocators.forPart(this));
        }
        return true;
    }

    @Override
    public void getBoxes(IPartCollisionHelper bch) {
        // AE2 BusCollisionHelper 的局部 Z 轴指向部件面外侧（世界 Z = 16 - modelZ），
        // 与 prototype_camera_on.json（collar 4..6 / body 2..4 / lens 1..2）逐像素对齐
        bch.addBox(5, 5, 10, 11, 11, 12);
        bch.addBox(3, 4, 12, 13, 12, 14);
        bch.addBox(5, 5, 14, 11, 11, 15);
    }

    @Override
    public float getCableConnectionLength(AECableType cable) {
        return 6.0F;
    }

    @Override
    public IPartModel getStaticModels() {
        if (!isPowered()) {
            return MODELS_OFF;
        }
        return this.cameraEnabled ? MODELS_ON : MODELS_STANDBY;
    }

    @Override
    public void writeToNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.writeToNBT(data, registries);
        data.putBoolean(TAG_ENABLED, this.cameraEnabled);
        data.putInt(TAG_FOV, this.cameraFov);
        data.putBoolean(TAG_GLOW, this.glowEnabled);
        data.putBoolean(TAG_NIGHT_VISION, this.nightVisionEnabled);
        data.putBoolean(TAG_PANORAMIC, this.panoramicEnabled);
    }

    @Override
    public void readFromNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.readFromNBT(data, registries);
        this.cameraEnabled = !data.contains(TAG_ENABLED) || data.getBoolean(TAG_ENABLED);
        this.cameraFov = data.contains(TAG_FOV)
                ? Math.max(MIN_FOV, Math.min(MAX_FOV, data.getInt(TAG_FOV)))
                : DEFAULT_FOV;
        this.glowEnabled = data.getBoolean(TAG_GLOW);
        this.nightVisionEnabled = data.getBoolean(TAG_NIGHT_VISION);
        this.panoramicEnabled = data.getBoolean(TAG_PANORAMIC);
        getMainNode().setIdlePowerUsage(this.cameraEnabled ? IDLE_POWER_ON : IDLE_POWER_OFF);
    }

    @Override
    public void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeBoolean(this.cameraEnabled);
    }

    @Override
    public boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean superChanged = super.readFromStream(data);
        boolean wasEnabled = this.cameraEnabled;
        this.cameraEnabled = data.readBoolean();
        return superChanged || (wasEnabled != this.cameraEnabled);
    }

    @Override
    public void writeVisualStateToNBT(CompoundTag data) {
        super.writeVisualStateToNBT(data);
        data.putBoolean(TAG_ENABLED, this.cameraEnabled);
    }

    @Override
    public void readVisualStateFromNBT(CompoundTag data) {
        super.readVisualStateFromNBT(data);
        this.cameraEnabled = !data.contains(TAG_ENABLED) || data.getBoolean(TAG_ENABLED);
    }
}
