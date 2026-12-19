package com.cheesexiaolv.monitornet.client.gui;

import java.util.Locale;
import java.util.Objects;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.Parts.PrototypeCameraPart;
import com.cheesexiaolv.monitornet.client.CameraFeedRenderer;
import com.cheesexiaolv.monitornet.menu.PrototypeCameraMenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.Vec3;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;

/**
 * 试作型 ME 摄像头的客户端界面：16:9 实时监控画面（208×117），
 * 下方提供开关、视场角滑条、发光 / 夜视 / 全景开关；关闭时保留暗屏扫描线且无文字。
 */
public class PrototypeCameraScreen extends AEBaseScreen<PrototypeCameraMenu> {

    private static final int GUI_WIDTH = 224;
    private static final int GUI_HEIGHT = 194;
    private static final int VIEW_X = 8;
    private static final int VIEW_Y = 20;
    private static final int VIEW_W = 208;
    private static final int VIEW_H = 117;

    private static final int ROW1_Y = 146;
    private static final int ROW2_Y = 168;
    private static final int CTRL_H = 18;

    private static final int COL_SCREEN_BG = 0xFF10141C;
    private static final int COL_SCANLINE = 0x0CFFFFFF;
    private static final int COL_BRACKET = 0xC0D8F3FF;
    private static final int COL_HUD_BG = 0x880B1018;
    private static final int COL_LIVE = 0xFF48F080;
    private static final int COL_REC_DOT = 0xFFFF4A4A;
    private static final int COL_OFF = 0xFF8A90A2;
    private static final int COL_NO_POWER = 0xFFF05A5A;
    private static final int COL_TEXT_LIGHT = 0xFFE6ECF5;

    private FlatButton toggleButton;
    private CameraFovSlider fovSlider;
    private FlatButton glowButton;
    private FlatButton nightVisionButton;
    private FlatButton panoramicButton;

    @Nullable
    private Boolean enabledOverride;
    @Nullable
    private Integer fovOverride;
    @Nullable
    private Boolean glowOverride;
    @Nullable
    private Boolean nightVisionOverride;
    @Nullable
    private Boolean panoramicOverride;

    private boolean lastSyncedEnabled = true;
    private int lastSyncedFov = PrototypeCameraPart.DEFAULT_FOV;
    private boolean lastSyncedGlow;
    private boolean lastSyncedNightVision;
    private boolean lastSyncedPanoramic;

    public PrototypeCameraScreen(PrototypeCameraMenu menu, Inventory playerInventory, Component title,
            ScreenStyle style) {
        super(menu, playerInventory, title, style);
        this.imageWidth = GUI_WIDTH;
        this.imageHeight = GUI_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        this.lastSyncedEnabled = this.menu.cameraEnabled;
        this.lastSyncedFov = this.menu.cameraFov;
        this.lastSyncedGlow = this.menu.glowEnabled;
        this.lastSyncedNightVision = this.menu.nightVisionEnabled;
        this.lastSyncedPanoramic = this.menu.panoramicEnabled;

        // 第一行：开关 (72) + 间距 (4) + 视场角滑条 (132) = 208
        this.toggleButton = addRenderableWidget(new FlatButton(
                this.leftPos + 8, this.topPos + ROW1_Y, 72, CTRL_H,
                switchLabel(currentEnabled()),
                btn -> onTogglePressed()));
        this.fovSlider = addRenderableWidget(new CameraFovSlider(
                this.leftPos + 84, this.topPos + ROW1_Y, 132, CTRL_H,
                currentFov()));

        // 第二行：发光 (68) + 2 + 夜视 (68) + 2 + 全景 (68) = 208
        this.glowButton = addRenderableWidget(new FlatButton(
                this.leftPos + 8, this.topPos + ROW2_Y, 68, CTRL_H,
                glowLabel(currentGlow()),
                btn -> onGlowPressed()));
        this.nightVisionButton = addRenderableWidget(new FlatButton(
                this.leftPos + 78, this.topPos + ROW2_Y, 68, CTRL_H,
                nightVisionLabel(currentNightVision()),
                btn -> onNightVisionPressed()));
        this.panoramicButton = addRenderableWidget(new FlatButton(
                this.leftPos + 148, this.topPos + ROW2_Y, 68, CTRL_H,
                panoramicLabel(currentPanoramic()),
                btn -> onPanoramicPressed()));
    }

    @Override
    public void removed() {
        super.removed();
        CameraFeedRenderer.invalidateFrame();
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        // AbstractContainerScreen#mouseDragged 只处理物品槽快捷拖拽，不会向 children() 转发，需显式转给滑条
        if (button == 0 && this.fovSlider != null && this.fovSlider.isDragging()) {
            return this.fovSlider.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.fovSlider != null && this.fovSlider.isDragging()) {
            this.fovSlider.stopDragging();
            return this.fovSlider.mouseReleased(mouseX, mouseY, button);
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private boolean currentEnabled() {
        return this.enabledOverride != null ? this.enabledOverride : this.menu.cameraEnabled;
    }

    public int currentFov() {
        int raw = this.fovOverride != null ? this.fovOverride : this.menu.cameraFov;
        return Math.max(PrototypeCameraPart.MIN_FOV, Math.min(PrototypeCameraPart.MAX_FOV, raw));
    }

    public boolean currentGlow() {
        return this.glowOverride != null ? this.glowOverride : this.menu.glowEnabled;
    }

    public boolean currentNightVision() {
        return this.nightVisionOverride != null ? this.nightVisionOverride : this.menu.nightVisionEnabled;
    }

    public boolean currentPanoramic() {
        return this.panoramicOverride != null ? this.panoramicOverride : this.menu.panoramicEnabled;
    }

    private void onTogglePressed() {
        boolean next = !currentEnabled();
        this.enabledOverride = next;
        this.menu.sendSetCameraEnabled(next);
        CameraFeedRenderer.invalidateFrame();
        refreshButtonLabels();
    }

    private void onGlowPressed() {
        boolean next = !currentGlow();
        this.glowOverride = next;
        this.menu.sendSetGlowEnabled(next);
        refreshButtonLabels();
    }

    private void onNightVisionPressed() {
        boolean next = !currentNightVision();
        this.nightVisionOverride = next;
        this.menu.sendSetNightVisionEnabled(next);
        refreshButtonLabels();
    }

    private void onPanoramicPressed() {
        boolean next = !currentPanoramic();
        this.panoramicOverride = next;
        this.menu.sendSetPanoramicEnabled(next);
        refreshButtonLabels();
    }

    private void refreshButtonLabels() {
        if (this.toggleButton != null) {
            this.toggleButton.setMessage(switchLabel(currentEnabled()));
        }
        if (this.glowButton != null) {
            this.glowButton.setMessage(glowLabel(currentGlow()));
        }
        if (this.nightVisionButton != null) {
            this.nightVisionButton.setMessage(nightVisionLabel(currentNightVision()));
        }
        if (this.panoramicButton != null) {
            this.panoramicButton.setMessage(panoramicLabel(currentPanoramic()));
        }
    }

    private static Component switchLabel(boolean enabled) {
        return Component.translatable(
                enabled ? "gui.ae_monitornet.camera.btn.switch_on" : "gui.ae_monitornet.camera.btn.switch_off");
    }

    private static Component glowLabel(boolean enabled) {
        return Component.translatable(
                enabled ? "gui.ae_monitornet.camera.glow.on" : "gui.ae_monitornet.camera.glow.off");
    }

    private static Component nightVisionLabel(boolean enabled) {
        return Component.translatable(
                enabled ? "gui.ae_monitornet.camera.nv.on" : "gui.ae_monitornet.camera.nv.off");
    }

    private static Component panoramicLabel(boolean enabled) {
        return Component.translatable(
                enabled ? "gui.ae_monitornet.camera.pano.on" : "gui.ae_monitornet.camera.pano.off");
    }

    private static Component fovLabel(int fov) {
        return Component.translatable("gui.ae_monitornet.camera.fov", fov);
    }

    public boolean isFeedActiveOnClient() {
        if (!currentEnabled() || !this.menu.networkPowered || this.menu.dimensionId.isEmpty()) {
            return false;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().toString().equals(this.menu.dimensionId)) {
            return false;
        }
        return level.hasChunk(this.menu.posX >> 4, this.menu.posZ >> 4);
    }

    public Direction getFacingDirection() {
        return Direction.from3DDataValue(this.menu.facingOrdinal);
    }

    public Vec3 getLensPosition() {
        Direction dir = getFacingDirection();
        return new Vec3(
                this.menu.posX + 0.5 + dir.getStepX() * 0.51,
                this.menu.posY + 0.5 + dir.getStepY() * 0.51,
                this.menu.posZ + 0.5 + dir.getStepZ() * 0.51);
    }

    public int getTargetKey() {
        return Objects.hash(
                this.menu.dimensionId,
                this.menu.posX,
                this.menu.posY,
                this.menu.posZ,
                this.menu.facingOrdinal,
                currentFov(),
                currentGlow(),
                currentNightVision());
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        if (this.menu.cameraEnabled != this.lastSyncedEnabled) {
            this.lastSyncedEnabled = this.menu.cameraEnabled;
            if (this.enabledOverride != null && this.enabledOverride == this.menu.cameraEnabled) {
                this.enabledOverride = null;
            }
        }
        if (this.menu.cameraFov != this.lastSyncedFov) {
            this.lastSyncedFov = this.menu.cameraFov;
            if (this.fovOverride == null || this.fovOverride == this.menu.cameraFov) {
                this.fovOverride = null;
                if (this.fovSlider != null && !this.fovSlider.isDragging()) {
                    this.fovSlider.syncFromFov(currentFov());
                }
            }
        }
        if (this.menu.glowEnabled != this.lastSyncedGlow) {
            this.lastSyncedGlow = this.menu.glowEnabled;
            if (this.glowOverride != null && this.glowOverride == this.menu.glowEnabled) {
                this.glowOverride = null;
            }
        }
        if (this.menu.nightVisionEnabled != this.lastSyncedNightVision) {
            this.lastSyncedNightVision = this.menu.nightVisionEnabled;
            if (this.nightVisionOverride != null && this.nightVisionOverride == this.menu.nightVisionEnabled) {
                this.nightVisionOverride = null;
            }
        }
        if (this.menu.panoramicEnabled != this.lastSyncedPanoramic) {
            this.lastSyncedPanoramic = this.menu.panoramicEnabled;
            if (this.panoramicOverride != null && this.panoramicOverride == this.menu.panoramicEnabled) {
                this.panoramicOverride = null;
            }
        }
        refreshButtonLabels();
    }

    @Override
    public void drawBG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY,
            float partialTicks) {
        super.drawBG(guiGraphics, offsetX, offsetY, mouseX, mouseY, partialTicks);

        int vx = offsetX + VIEW_X;
        int vy = offsetY + VIEW_Y;
        boolean feedActive = isFeedActiveOnClient();

        if (feedActive && CameraFeedRenderer.hasValidFrame()) {
            CameraFeedRenderer.drawFeed(guiGraphics, vx, vy, VIEW_W, VIEW_H);
            if (!currentPanoramic()) {
                drawLiveOverlay(guiGraphics, vx, vy);
            }
        } else {
            drawPlaceholderOverlay(guiGraphics, vx, vy, feedActive);
        }
    }

    private void drawLiveOverlay(GuiGraphics guiGraphics, int vx, int vy) {
        // 监控取景框四角标线
        int len = 9;
        guiGraphics.fill(vx + 4, vy + 4, vx + 4 + len, vy + 5, COL_BRACKET);
        guiGraphics.fill(vx + 4, vy + 4, vx + 5, vy + 4 + len, COL_BRACKET);

        guiGraphics.fill(vx + VIEW_W - 4 - len, vy + 4, vx + VIEW_W - 4, vy + 5, COL_BRACKET);
        guiGraphics.fill(vx + VIEW_W - 5, vy + 4, vx + VIEW_W - 4, vy + 4 + len, COL_BRACKET);

        guiGraphics.fill(vx + 4, vy + VIEW_H - 5, vx + 4 + len, vy + VIEW_H - 4, COL_BRACKET);
        guiGraphics.fill(vx + 4, vy + VIEW_H - 4 - len, vx + 5, vy + VIEW_H - 4, COL_BRACKET);

        guiGraphics.fill(vx + VIEW_W - 4 - len, vy + VIEW_H - 5, vx + VIEW_W - 4, vy + VIEW_H - 4, COL_BRACKET);
        guiGraphics.fill(vx + VIEW_W - 5, vy + VIEW_H - 4 - len, vx + VIEW_W - 4, vy + VIEW_H - 4, COL_BRACKET);

        // 左上角闪烁 REC 徽标
        boolean blink = (System.currentTimeMillis() / 600L) % 2L == 0L;
        guiGraphics.fill(vx + 7, vy + 7, vx + 39, vy + 18, COL_HUD_BG);
        if (blink) {
            guiGraphics.fill(vx + 10, vy + 10, vx + 15, vy + 15, COL_REC_DOT);
        }
        guiGraphics.drawString(this.font, "REC", vx + 18, vy + 9, COL_TEXT_LIGHT, false);

        // 底部半透明坐标与朝向条
        guiGraphics.fill(vx, vy + VIEW_H - 13, vx + VIEW_W, vy + VIEW_H, COL_HUD_BG);
        String dirTag = getFacingDirection().getName().toUpperCase(Locale.ROOT);
        String coords = new BlockPos(this.menu.posX, this.menu.posY, this.menu.posZ).toShortString();
        guiGraphics.drawString(this.font, dirTag + "  " + coords, vx + 6, vy + VIEW_H - 10, COL_TEXT_LIGHT, false);
    }

    private void drawPlaceholderOverlay(GuiGraphics guiGraphics, int vx, int vy, boolean feedActive) {
        guiGraphics.fill(vx, vy, vx + VIEW_W, vy + VIEW_H, COL_SCREEN_BG);
        for (int y = vy + 1; y < vy + VIEW_H; y += 3) {
            guiGraphics.fill(vx, y, vx + VIEW_W, y + 1, COL_SCANLINE);
        }
        // 摄像头关闭时保留扫描线背景，不显示任何文字
        if (!currentEnabled()) {
            return;
        }

        Component primary;
        int primaryColor = COL_TEXT_LIGHT;
        if (!this.menu.networkPowered) {
            primary = Component.translatable("gui.ae_monitornet.camera.overlay.no_power");
            primaryColor = COL_NO_POWER;
        } else if (CameraFeedRenderer.hasError()) {
            primary = Component.translatable("gui.ae_monitornet.camera.overlay.error");
            primaryColor = COL_NO_POWER;
        } else {
            primary = Component.translatable(feedActive
                    ? "gui.ae_monitornet.camera.overlay.connecting"
                    : "gui.ae_monitornet.camera.overlay.no_power");
        }

        int pw = this.font.width(primary);
        int centerY = vy + (VIEW_H - this.font.lineHeight) / 2;
        guiGraphics.drawString(this.font, primary, vx + (VIEW_W - pw) / 2, centerY, primaryColor, false);
    }

    @Override
    public void drawFG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY) {
        int textColor = this.style.getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB();

        // 右上角状态指示灯 + 标签
        Component statusText;
        int dotColor;
        if (!this.menu.networkPowered) {
            statusText = Component.translatable("gui.ae_monitornet.camera.status.no_power");
            dotColor = COL_NO_POWER;
        } else if (currentEnabled()) {
            statusText = Component.translatable("gui.ae_monitornet.camera.status.live");
            dotColor = COL_LIVE;
        } else {
            statusText = Component.translatable("gui.ae_monitornet.camera.status.off");
            dotColor = COL_OFF;
        }
        int sw = this.font.width(statusText);
        int statusX = GUI_WIDTH - 10 - sw;
        guiGraphics.fill(statusX - 8, 8, statusX - 3, 13, dotColor);
        guiGraphics.drawString(this.font, statusText, statusX, 6, textColor, false);

        // 状态灯左侧紧凑显示当前朝向
        String dirShort = getFacingDirection().getName().toUpperCase(Locale.ROOT);
        int dw = this.font.width(dirShort);
        guiGraphics.drawString(this.font, dirShort, statusX - 14 - dw, 6, 0xFF5D6475, false);
    }

    private final class CameraFovSlider extends AbstractSliderButton {

        private int lastSentFov;
        private boolean dragging;

        CameraFovSlider(int x, int y, int width, int height, int initialFov) {
            super(x, y, width, height, fovLabel(initialFov), fovToNormalized(initialFov));
            this.lastSentFov = initialFov;
        }

        boolean isDragging() {
            return this.dragging;
        }

        void stopDragging() {
            this.dragging = false;
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            this.dragging = true;
            super.onClick(mouseX, mouseY);
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            this.dragging = false;
            super.onRelease(mouseX, mouseY);
        }

        void syncFromFov(int fov) {
            this.value = fovToNormalized(fov);
            this.lastSentFov = fov;
            updateMessage();
        }

        private int normalizedToFov() {
            int span = PrototypeCameraPart.MAX_FOV - PrototypeCameraPart.MIN_FOV;
            return PrototypeCameraPart.MIN_FOV + (int) Math.round(this.value * span);
        }

        private static double fovToNormalized(int fov) {
            int span = PrototypeCameraPart.MAX_FOV - PrototypeCameraPart.MIN_FOV;
            return Math.max(0.0, Math.min(1.0, (double) (fov - PrototypeCameraPart.MIN_FOV) / span));
        }

        @Override
        protected void updateMessage() {
            setMessage(fovLabel(normalizedToFov()));
        }

        @Override
        protected void applyValue() {
            int fov = normalizedToFov();
            fovOverride = fov;
            if (fov != this.lastSentFov) {
                this.lastSentFov = fov;
                menu.sendSetCameraFov(fov);
            }
        }
    }
}
