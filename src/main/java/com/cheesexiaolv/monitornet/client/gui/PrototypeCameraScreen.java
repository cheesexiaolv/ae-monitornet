package com.cheesexiaolv.monitornet.client.gui;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.AeMonitorNet;
import com.cheesexiaolv.monitornet.Parts.PrototypeCameraPart;
import com.cheesexiaolv.monitornet.client.CameraFeedRenderer;
import com.cheesexiaolv.monitornet.menu.PrototypeCameraMenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.Vec3;

import appeng.client.Point;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.ICompositeWidget;
import appeng.client.gui.Icon;
import appeng.client.gui.Tooltip;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AE2Button;
import appeng.client.gui.widgets.IconButton;
import appeng.core.AppEng;

/**
 * 试作型 ME 摄像头的客户端界面（AE2 1.21.1 原生风格）。
 *
 * <p>使用 {@code generatedBackground}（210×161）、左侧 {@code VerticalButtonBar}（4 枚 18×20 精灵开关）、
 * 凹槽 16:9 实时视口（外框 194×110，内画面 192×108）、底部 {@link ICompositeWidget} 视场角滑条与原生 {@link AE2Button} 重置按钮。
 * 关闭时保留暗屏扫描线且无文字；所有面板文字色均读取 {@link PaletteColor} 以兼容暗黑资源包。
 */
public class PrototypeCameraScreen extends AEBaseScreen<PrototypeCameraMenu> {

    private static final ResourceLocation CAMERA_ICONS =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "textures/gui/camera_icons.png");
    private static final int ICON_SHEET_W = 64;
    private static final int ICON_SHEET_H = 32;
    private static final int ICON_SIZE = 16;

    private static final int GUI_WIDTH = 210;
    private static final int FRAME_X = 8;
    private static final int FRAME_Y = 19;
    private static final int FRAME_W = 194;
    private static final int FRAME_H = 110;
    private static final int VIEW_X = 9;
    private static final int VIEW_Y = 20;
    private static final int VIEW_W = 192;
    private static final int VIEW_H = 108;

    private static final int FOV_READOUT_CENTER_X = 140;
    private static final int FOV_READOUT_Y = 139;

    // AE2 1.21.1 冷靛灰与低饱和语义色（与 ae2-modern-style 规范一致）
    private static final int COL_HIGHLIGHT = 0xFFF2F2F2;
    private static final int COL_RECESS_SHADOW = 0xFF696D88;
    private static final int COL_TRACK_FILL = 0xFF9A9FB4;
    private static final int COL_SLIDER_FILL = 0xFF7DA9D2;
    private static final int COL_SLIDER_SHADE = 0xFF517497;
    private static final int COL_SCREEN_BG = 0xFF1B1F2E;
    private static final int COL_SCANLINE = 0x0CFFFFFF;
    private static final int COL_BRACKET = 0xC0D8F3FF;
    private static final int COL_HUD_BG = 0x8810141E;
    private static final int COL_LIVE = 0xFF7ED27D;
    private static final int COL_REC_DOT = 0xFFC1424B;
    private static final int COL_OFF = 0xFF878FA5;
    private static final int COL_NO_POWER = 0xFFC1424B;
    private static final int COL_TEXT_LIGHT = 0xFFE6ECF5;

    private final CameraFovSlider fovSlider;
    private final AE2Button resetFovButton;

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

        this.lastSyncedEnabled = menu.cameraEnabled;
        this.lastSyncedFov = menu.cameraFov;
        this.lastSyncedGlow = menu.glowEnabled;
        this.lastSyncedNightVision = menu.nightVisionEnabled;
        this.lastSyncedPanoramic = menu.panoramicEnabled;

        // 左侧原生 VerticalButtonBar（18×20 底板 + 22px 步长）
        addToLeftToolbar(new CameraToolbarToggleButton(
                0, this::currentEnabled, this::onTogglePressed,
                () -> List.of(
                        switchLabel(currentEnabled()),
                        Component.translatable("gui.ae_monitornet.camera.tip.power"))));
        addToLeftToolbar(new CameraToolbarToggleButton(
                1, this::currentGlow, this::onGlowPressed,
                () -> List.of(
                        glowLabel(currentGlow()),
                        Component.translatable("gui.ae_monitornet.camera.tip.glow"))));
        addToLeftToolbar(new CameraToolbarToggleButton(
                2, this::currentNightVision, this::onNightVisionPressed,
                () -> List.of(
                        nightVisionLabel(currentNightVision()),
                        Component.translatable("gui.ae_monitornet.camera.tip.nv"))));
        addToLeftToolbar(new CameraToolbarToggleButton(
                3, this::currentPanoramic, this::onPanoramicPressed,
                () -> List.of(
                        panoramicLabel(currentPanoramic()),
                        Component.translatable("gui.ae_monitornet.camera.tip.pano"))));

        // 底部控制行：ICompositeWidget 凹槽 FOV 滑条 + 原生 AE2Button 重置按钮
        this.fovSlider = new CameraFovSlider();
        this.widgets.add("fovSlider", this.fovSlider);
        this.resetFovButton = this.widgets.addButton(
                "resetFov",
                Component.translatable("gui.ae_monitornet.camera.btn.reset"),
                this::onResetFovPressed);
    }

    @Override
    public void removed() {
        super.removed();
        CameraFeedRenderer.invalidateFrame();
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
    }

    private void onGlowPressed() {
        boolean next = !currentGlow();
        this.glowOverride = next;
        this.menu.sendSetGlowEnabled(next);
    }

    private void onNightVisionPressed() {
        boolean next = !currentNightVision();
        this.nightVisionOverride = next;
        this.menu.sendSetNightVisionEnabled(next);
    }

    private void onPanoramicPressed() {
        boolean next = !currentPanoramic();
        this.panoramicOverride = next;
        this.menu.sendSetPanoramicEnabled(next);
    }

    private void onResetFovPressed() {
        setFovValue(PrototypeCameraPart.DEFAULT_FOV);
    }

    private void setFovValue(int fov) {
        int clamped = Math.max(PrototypeCameraPart.MIN_FOV, Math.min(PrototypeCameraPart.MAX_FOV, fov));
        int prev = currentFov();
        this.fovOverride = clamped;
        if (clamped != prev) {
            this.menu.sendSetCameraFov(clamped);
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
            if (!this.fovSlider.isDragging()
                    && this.fovOverride != null
                    && this.fovOverride == this.menu.cameraFov) {
                this.fovOverride = null;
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
        this.resetFovButton.active = currentFov() != PrototypeCameraPart.DEFAULT_FOV;
    }

    @Override
    public void drawBG(GuiGraphics guiGraphics, int offsetX, int offsetY, int mouseX, int mouseY,
            float partialTicks) {
        super.drawBG(guiGraphics, offsetX, offsetY, mouseX, mouseY, partialTicks);

        // AE2 凹槽 1px #F2F2F2 亮白外框（194×110，内含 192×108 精确 16:9 画面）
        drawOutline(guiGraphics, offsetX + FRAME_X, offsetY + FRAME_Y, FRAME_W, FRAME_H, COL_HIGHLIGHT);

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
        int len = 8;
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
        guiGraphics.fill(vx + 7, vy + 7, vx + 38, vy + 18, COL_HUD_BG);
        if (blink) {
            guiGraphics.fill(vx + 10, vy + 10, vx + 15, vy + 15, COL_REC_DOT);
        }
        guiGraphics.drawString(this.font, "REC", vx + 17, vy + 9, COL_TEXT_LIGHT, false);

        // 底部半透明坐标与朝向条
        guiGraphics.fill(vx, vy + VIEW_H - 13, vx + VIEW_W, vy + VIEW_H, COL_HUD_BG);
        String dirTag = getFacingDirection().getName().toUpperCase(Locale.ROOT);
        String coords = new BlockPos(this.menu.posX, this.menu.posY, this.menu.posZ).toShortString();
        guiGraphics.drawString(this.font, dirTag + "  " + coords, vx + 6, vy + VIEW_H - 10, COL_TEXT_LIGHT, false);
    }

    private void drawPlaceholderOverlay(GuiGraphics guiGraphics, int vx, int vy, boolean feedActive) {
        guiGraphics.fill(vx, vy, vx + VIEW_W, vy + VIEW_H, COL_SCREEN_BG);
        // 凹槽顶部 2px 内阴影
        guiGraphics.fill(vx, vy, vx + VIEW_W, vy + 2, COL_RECESS_SHADOW);
        for (int y = vy + 3; y < vy + VIEW_H; y += 3) {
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
        int mutedColor = this.style.getColor(PaletteColor.MUTED_TEXT_COLOR).toARGB();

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
        int statusX = GUI_WIDTH - 8 - sw;
        guiGraphics.fill(statusX - 6, 9, statusX - 3, 12, dotColor);
        guiGraphics.drawString(this.font, statusText, statusX, 6, textColor, false);

        // 状态灯左侧紧凑显示当前朝向
        String dirShort = getFacingDirection().getName().toUpperCase(Locale.ROOT);
        int dw = this.font.width(dirShort);
        guiGraphics.drawString(this.font, dirShort, statusX - 10 - dw, 6, mutedColor, false);

        // 底部滑条与重置按钮之间的 FOV 读数（居中于 x=140，共享 yCenter=142.5）
        String fovText = currentFov() + "°";
        int fw = this.font.width(fovText);
        guiGraphics.drawString(this.font, fovText, FOV_READOUT_CENTER_X - fw / 2, FOV_READOUT_Y, textColor, false);
    }

    private static void drawOutline(GuiGraphics guiGraphics, int x, int y, int w, int h, int color) {
        guiGraphics.fill(x, y, x + w, y + 1, color);
        guiGraphics.fill(x, y + h - 1, x + w, y + h, color);
        guiGraphics.fill(x, y, x + 1, y + h, color);
        guiGraphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    /**
     * 左侧工具栏开关按钮：复用 AE2 原生 {@code states.png} 18×20 底板，
     * 叠加本模组 {@code camera_icons.png} 16×16 单色工业剪影（第 0 行 ON、第 1 行 OFF）。
     */
    private static final class CameraToolbarToggleButton extends IconButton {

        private final int iconCol;
        private final BooleanSupplier stateSupplier;
        private final Supplier<List<Component>> tooltipSupplier;

        CameraToolbarToggleButton(int iconCol, BooleanSupplier stateSupplier, Runnable onToggle,
                Supplier<List<Component>> tooltipSupplier) {
            super(btn -> onToggle.run());
            this.iconCol = iconCol;
            this.stateSupplier = stateSupplier;
            this.tooltipSupplier = tooltipSupplier;
        }

        @Override
        protected Icon getIcon() {
            return null;
        }

        @Override
        public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partial) {
            if (!this.visible) {
                return;
            }
            boolean hovered = this.isHovered();
            boolean isOn = this.stateSupplier.getAsBoolean();
            int yOffset = hovered ? 1 : 0;

            Icon bg = hovered ? Icon.TOOLBAR_BUTTON_BACKGROUND_HOVER
                    : (isOn ? Icon.TOOLBAR_BUTTON_BACKGROUND_FOCUS : Icon.TOOLBAR_BUTTON_BACKGROUND);
            bg.getBlitter().dest(getX() - 1, getY() + yOffset, 18, 20).zOffset(2).blit(guiGraphics);

            int u = this.iconCol * ICON_SIZE;
            int v = isOn ? 0 : ICON_SIZE;
            Blitter.texture(CAMERA_ICONS, ICON_SHEET_W, ICON_SHEET_H)
                    .src(u, v, ICON_SIZE, ICON_SIZE)
                    .dest(getX(), getY() + 1 + yOffset)
                    .zOffset(3)
                    .blit(guiGraphics);
        }

        @Override
        public List<Component> getTooltipMessage() {
            return this.tooltipSupplier.get();
        }
    }

    /**
     * AE2 原生 {@link ICompositeWidget} 凹槽视场角滑条。
     *
     * <p>直接接收 {@code AEBaseScreen} 派发的 {@code onMouseDown/Drag/Up/Wheel} 事件，
     * 避免原版 {@code AbstractContainerScreen#mouseDragged} 不转发给普通 {@code AbstractSliderButton} 的坑。
     * 滑块直接复用 AE2 {@code big_scroller} 精灵（12×15），外框保留完整 1px {@code #F2F2F2} 高光。
     */
    private final class CameraFovSlider implements ICompositeWidget {

        private static final int THUMB_W = 12;
        private static final int THUMB_H = 15;
        private static final ResourceLocation THUMB_SPRITE = AppEng.makeId("big_scroller");

        private int x;
        private int y;
        private int width = 114;
        private int height = 17;
        private boolean dragging;

        boolean isDragging() {
            return this.dragging;
        }

        @Override
        public void setPosition(Point position) {
            this.x = position.getX();
            this.y = position.getY();
        }

        @Override
        public void setSize(int width, int height) {
            if (width > 0) {
                this.width = width;
            }
            if (height > 0) {
                this.height = height;
            }
        }

        @Override
        public Rect2i getBounds() {
            return new Rect2i(this.x, this.y, this.width, this.height);
        }

        @Override
        public void drawForegroundLayer(GuiGraphics guiGraphics, Rect2i bounds, Point mouse) {
            // AE2 凹槽轨道（外 1px #F2F2F2 框 + 顶 2px #696D88 内阴影 + #9A9FB4 凹底）
            drawOutline(guiGraphics, this.x, this.y, this.width, this.height, COL_HIGHLIGHT);
            guiGraphics.fill(this.x + 1, this.y + 1, this.x + this.width - 1, this.y + 3, COL_RECESS_SHADOW);
            guiGraphics.fill(this.x + 1, this.y + 3, this.x + this.width - 1, this.y + this.height - 1, COL_TRACK_FILL);

            int fov = currentFov();
            int span = PrototypeCameraPart.MAX_FOV - PrototypeCameraPart.MIN_FOV;
            double ratio = Mth.clamp((double) (fov - PrototypeCameraPart.MIN_FOV) / span, 0.0, 1.0);
            int travel = Math.max(1, this.width - 2 - THUMB_W);
            int thumbX = this.x + 1 + (int) Math.round(ratio * travel);
            int thumbY = this.y + 1 + Math.max(0, (this.height - 2 - THUMB_H) / 2);

            int fillW = thumbX - (this.x + 1);
            if (fillW > 0) {
                guiGraphics.fill(this.x + 1, this.y + 1, this.x + 1 + fillW, this.y + 3, COL_SLIDER_SHADE);
                guiGraphics.fill(this.x + 1, this.y + 3, this.x + 1 + fillW, this.y + this.height - 1, COL_SLIDER_FILL);
            }

            // 轨道内左侧紧凑 "FOV" 标签
            int labelColor = fillW > 26
                    ? COL_HIGHLIGHT
                    : style.getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB();
            guiGraphics.drawString(font, "FOV", this.x + 4, this.y + (this.height - font.lineHeight) / 2 + 1,
                    labelColor, false);

            // AE2 原生 12×15 big_scroller 滑块键帽
            Blitter.guiSprite(THUMB_SPRITE).dest(thumbX, thumbY).blit(guiGraphics);
        }

        private void updateFromMouseX(int mouseX) {
            int travel = Math.max(1, this.width - 2 - THUMB_W);
            double ratio = Mth.clamp((double) (mouseX - (this.x + 1) - THUMB_W / 2.0) / travel, 0.0, 1.0);
            int span = PrototypeCameraPart.MAX_FOV - PrototypeCameraPart.MIN_FOV;
            int fov = PrototypeCameraPart.MIN_FOV + (int) Math.round(ratio * span);
            setFovValue(fov);
        }

        @Override
        public boolean onMouseDown(Point mousePos, int button) {
            if (button != 0) {
                return false;
            }
            this.dragging = true;
            updateFromMouseX(mousePos.getX());
            return true;
        }

        @Override
        public boolean onMouseDrag(Point mousePos, int button) {
            if (button != 0 || !this.dragging) {
                return false;
            }
            updateFromMouseX(mousePos.getX());
            return true;
        }

        @Override
        public boolean onMouseUp(Point mousePos, int button) {
            if (button == 0 && this.dragging) {
                this.dragging = false;
                return true;
            }
            return false;
        }

        @Override
        public boolean wantsAllMouseUpEvents() {
            return true;
        }

        @Override
        public boolean onMouseWheel(Point mousePos, double delta) {
            int step = delta > 0 ? 5 : -5;
            setFovValue(currentFov() + step);
            return true;
        }

        @Nullable
        @Override
        public Tooltip getTooltip(int mouseX, int mouseY) {
            return new Tooltip(
                    fovLabel(currentFov()),
                    Component.translatable("gui.ae_monitornet.camera.tip.fov"));
        }
    }
}
