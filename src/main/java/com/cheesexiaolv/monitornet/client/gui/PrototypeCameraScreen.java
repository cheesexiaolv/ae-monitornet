package com.cheesexiaolv.monitornet.client.gui;

import java.util.Locale;
import java.util.Objects;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.Parts.PrototypeCameraPart;
import com.cheesexiaolv.monitornet.client.CameraFeedRenderer;
import com.cheesexiaolv.monitornet.menu.PrototypeCameraMenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
 * 试作型 ME 摄像头的客户端界面：显示 16:9 实时监控画面（208×117），并提供摄像头开关与状态读数。
 */
public class PrototypeCameraScreen extends AEBaseScreen<PrototypeCameraMenu> {

    private static final int GUI_WIDTH = 224;
    private static final int GUI_HEIGHT = 172;
    private static final int VIEW_X = 8;
    private static final int VIEW_Y = 20;
    private static final int VIEW_W = 208;
    private static final int VIEW_H = 117;

    private static final int COL_SCREEN_BG = 0xFF10141C;
    private static final int COL_SCANLINE = 0x0CFFFFFF;
    private static final int COL_BRACKET = 0xC0D8F3FF;
    private static final int COL_HUD_BG = 0x880B1018;
    private static final int COL_LIVE = 0xFF48F080;
    private static final int COL_REC_DOT = 0xFFFF4A4A;
    private static final int COL_OFF = 0xFF8A90A2;
    private static final int COL_NO_POWER = 0xFFF05A5A;
    private static final int COL_TEXT_LIGHT = 0xFFE6ECF5;
    private static final int COL_TEXT_DIM = 0xFF9BA5B8;

    private FlatButton toggleButton;
    @Nullable
    private Boolean enabledOverride;
    private boolean lastSyncedEnabled = true;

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
        this.toggleButton = addRenderableWidget(new FlatButton(
                this.leftPos + 8, this.topPos + 146, 96, 18,
                toggleLabel(currentEnabled()),
                btn -> onTogglePressed()));
    }

    @Override
    public void removed() {
        super.removed();
        CameraFeedRenderer.invalidateFrame();
    }

    private boolean currentEnabled() {
        return this.enabledOverride != null ? this.enabledOverride : this.menu.cameraEnabled;
    }

    private void onTogglePressed() {
        boolean next = !currentEnabled();
        this.enabledOverride = next;
        this.menu.sendSetCameraEnabled(next);
        CameraFeedRenderer.invalidateFrame();
        if (this.toggleButton != null) {
            this.toggleButton.setMessage(toggleLabel(next));
        }
    }

    private static Component toggleLabel(boolean enabled) {
        return Component.translatable(enabled ? "gui.ae_monitornet.camera.btn.on" : "gui.ae_monitornet.camera.btn.off");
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
                this.menu.posX + 0.5 + dir.getStepX() * 0.48,
                this.menu.posY + 0.5 + dir.getStepY() * 0.48,
                this.menu.posZ + 0.5 + dir.getStepZ() * 0.48);
    }

    public int getTargetKey() {
        return Objects.hash(this.menu.dimensionId, this.menu.posX, this.menu.posY, this.menu.posZ,
                this.menu.facingOrdinal);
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
        if (this.toggleButton != null) {
            this.toggleButton.setMessage(toggleLabel(currentEnabled()));
        }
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
            drawLiveOverlay(guiGraphics, vx, vy);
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

        Component primary;
        Component secondary = null;
        int primaryColor = COL_TEXT_LIGHT;
        if (!this.menu.networkPowered) {
            primary = Component.translatable("gui.ae_monitornet.camera.overlay.no_power");
            primaryColor = COL_NO_POWER;
        } else if (!currentEnabled()) {
            primary = Component.translatable("gui.ae_monitornet.camera.overlay.disabled");
            secondary = Component.translatable("gui.ae_monitornet.camera.overlay.disabled_hint");
        } else if (CameraFeedRenderer.hasError()) {
            primary = Component.translatable("gui.ae_monitornet.camera.overlay.error");
            primaryColor = COL_NO_POWER;
        } else {
            primary = Component.translatable(feedActive
                    ? "gui.ae_monitornet.camera.overlay.connecting"
                    : "gui.ae_monitornet.camera.overlay.no_power");
        }

        int pw = this.font.width(primary);
        int centerY = vy + (VIEW_H - this.font.lineHeight) / 2 - (secondary != null ? 6 : 0);
        guiGraphics.drawString(this.font, primary, vx + (VIEW_W - pw) / 2, centerY, primaryColor, false);
        if (secondary != null) {
            int sw = this.font.width(secondary);
            guiGraphics.drawString(this.font, secondary, vx + (VIEW_W - sw) / 2, centerY + 12, COL_TEXT_DIM, false);
        }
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

        // 右下角朝向与功耗读数
        Component dirName = Component.translatable("gui.ae_monitornet.camera.dir." + getFacingDirection().getName());
        Component facingLine = Component.translatable("gui.ae_monitornet.camera.facing", dirName);
        int fw = this.font.width(facingLine);
        guiGraphics.drawString(this.font, facingLine, GUI_WIDTH - 10 - fw, 146, textColor, false);

        String powerLine = currentEnabled()
                ? String.format(Locale.ROOT, "%.1f AE/t", PrototypeCameraPart.IDLE_POWER_ON)
                : "0 AE/t";
        int pw = this.font.width(powerLine);
        guiGraphics.drawString(this.font, powerLine, GUI_WIDTH - 10 - pw, 156, 0xFF5D6475, false);
    }
}
