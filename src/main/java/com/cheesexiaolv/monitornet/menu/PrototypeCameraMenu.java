package com.cheesexiaolv.monitornet.menu;

import com.cheesexiaolv.monitornet.Parts.PrototypeCameraPart;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;

/**
 * 试作型 ME 摄像头的服务端菜单，同步开关、供电状态、坐标、朝向与维度。
 */
public class PrototypeCameraMenu extends AEBaseMenu {

    public static final MenuType<PrototypeCameraMenu> TYPE = MenuTypeBuilder
            .create(PrototypeCameraMenu::new, PrototypeCameraPart.class)
            .withMenuTitle(PrototypeCameraPart::getName)
            .build("prototype_camera");

    @GuiSync(1)
    public boolean cameraEnabled = true;
    @GuiSync(2)
    public boolean networkPowered = false;
    @GuiSync(3)
    public int posX;
    @GuiSync(4)
    public int posY;
    @GuiSync(5)
    public int posZ;
    @GuiSync(6)
    public int facingOrdinal;
    @GuiSync(7)
    public String dimensionId = "";
    @GuiSync(8)
    public int cameraFov = PrototypeCameraPart.DEFAULT_FOV;
    @GuiSync(9)
    public boolean glowEnabled = false;
    @GuiSync(10)
    public boolean nightVisionEnabled = false;
    @GuiSync(11)
    public boolean panoramicEnabled = false;

    private final PrototypeCameraPart part;

    public PrototypeCameraMenu(int id, Inventory playerInventory, PrototypeCameraPart part) {
        super(TYPE, id, playerInventory, part);
        this.part = part;
        registerClientAction("setCameraEnabled", Boolean.class, this::setCameraEnabled);
        registerClientAction("setCameraFov", Integer.class, this::setCameraFov);
        registerClientAction("setGlowEnabled", Boolean.class, this::setGlowEnabled);
        registerClientAction("setNightVisionEnabled", Boolean.class, this::setNightVisionEnabled);
        registerClientAction("setPanoramicEnabled", Boolean.class, this::setPanoramicEnabled);
        if (!isClientSide()) {
            syncFromPart();
        }
    }

    @Override
    public void broadcastChanges() {
        if (!isClientSide() && isValidMenu()) {
            syncFromPart();
        }
        super.broadcastChanges();
    }

    private void syncFromPart() {
        this.cameraEnabled = this.part.isCameraEnabled();
        this.networkPowered = this.part.isPowered();
        this.facingOrdinal = this.part.getFacingDirection().get3DDataValue();
        this.cameraFov = this.part.getCameraFov();
        this.glowEnabled = this.part.isGlowEnabled();
        this.nightVisionEnabled = this.part.isNightVisionEnabled();
        this.panoramicEnabled = this.part.isPanoramicEnabled();
        if (this.part.getBlockEntity() != null) {
            BlockPos pos = this.part.getBlockEntity().getBlockPos();
            this.posX = pos.getX();
            this.posY = pos.getY();
            this.posZ = pos.getZ();
            if (this.part.getLevel() != null) {
                this.dimensionId = this.part.getLevel().dimension().location().toString();
            }
        }
    }

    private void setCameraEnabled(Boolean enabled) {
        this.part.setCameraEnabled(Boolean.TRUE.equals(enabled));
        this.cameraEnabled = this.part.isCameraEnabled();
    }

    private void setCameraFov(Integer fov) {
        this.part.setCameraFov(fov == null ? PrototypeCameraPart.DEFAULT_FOV : fov);
        this.cameraFov = this.part.getCameraFov();
    }

    private void setGlowEnabled(Boolean enabled) {
        this.part.setGlowEnabled(Boolean.TRUE.equals(enabled));
        this.glowEnabled = this.part.isGlowEnabled();
    }

    private void setNightVisionEnabled(Boolean enabled) {
        this.part.setNightVisionEnabled(Boolean.TRUE.equals(enabled));
        this.nightVisionEnabled = this.part.isNightVisionEnabled();
    }

    private void setPanoramicEnabled(Boolean enabled) {
        this.part.setPanoramicEnabled(Boolean.TRUE.equals(enabled));
        this.panoramicEnabled = this.part.isPanoramicEnabled();
    }

    public void sendSetCameraEnabled(boolean enabled) {
        sendClientAction("setCameraEnabled", enabled);
    }

    public void sendSetCameraFov(int fov) {
        sendClientAction("setCameraFov", fov);
    }

    public void sendSetGlowEnabled(boolean enabled) {
        sendClientAction("setGlowEnabled", enabled);
    }

    public void sendSetNightVisionEnabled(boolean enabled) {
        sendClientAction("setNightVisionEnabled", enabled);
    }

    public void sendSetPanoramicEnabled(boolean enabled) {
        sendClientAction("setPanoramicEnabled", enabled);
    }
}
