package com.cheesexiaolv.monitornet.client;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.cheesexiaolv.monitornet.AeMonitorNet;
import com.cheesexiaolv.monitornet.client.gui.PrototypeCameraScreen;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 零 Mixin 客户端实时摄像头渲染器。
 *
 * <p>仅当玩家正在打开 {@link PrototypeCameraScreen} 且目标摄像头处于「开启 + 供电 + 客户端已加载区块」状态时，
 * 在 {@link RenderFrameEvent.Pre} 中以 ~20 FPS 节流向主帧缓冲渲染一次摄像头视角，并立即缩放拷入
 * {@code 416×234}（16:9）离屏 {@link TextureTarget}，随后在 {@code finally} 中恢复投影矩阵并清空/重绑主帧缓冲，
 * 由原版紧接着正常完成主画面渲染与 GUI 叠加。
 */
@EventBusSubscriber(modid = AeMonitorNet.MODID, value = Dist.CLIENT)
public final class CameraFeedRenderer {

    private static final Logger LOGGER = LoggerFactory.getLogger(AeMonitorNet.MODID);

    public static final int FEED_W = 416;
    public static final int FEED_H = 234;
    private static final long CAPTURE_INTERVAL_NS = 50_000_000L; // ~20 FPS
    private static final int FLAG_GLOWING = 6;

    @Nullable
    private static final Method SET_SHARED_FLAG = resolveSetSharedFlag();

    private static final ProbeCamera PROBE_CAMERA = new ProbeCamera();

    @Nullable
    private static TextureTarget feedTarget;
    private static boolean hasValidFrame;
    private static boolean capturing;
    private static long lastCaptureNs;
    private static int lastTargetKey;
    @Nullable
    private static String lastError;
    private static boolean loggedError;

    private CameraFeedRenderer() {
    }

    public static boolean isCapturing() {
        return capturing;
    }

    public static boolean hasValidFrame() {
        return hasValidFrame && feedTarget != null;
    }

    public static boolean hasError() {
        return lastError != null;
    }

    public static void invalidateFrame() {
        hasValidFrame = false;
        lastCaptureNs = 0L;
        lastError = null;
        loggedError = false;
        lastTargetKey = 0;
    }

    @SubscribeEvent
    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        if (capturing) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof PrototypeCameraScreen screen)) {
            hasValidFrame = false;
            return;
        }
        if (!screen.isFeedActiveOnClient() || mc.level == null || mc.player == null || mc.noRender) {
            hasValidFrame = false;
            return;
        }

        int key = screen.getTargetKey();
        if (key != lastTargetKey) {
            lastTargetKey = key;
            hasValidFrame = false;
            lastError = null;
            loggedError = false;
            lastCaptureNs = 0L;
        }

        long now = System.nanoTime();
        if (hasValidFrame && (now - lastCaptureNs < CAPTURE_INTERVAL_NS)) {
            return;
        }

        captureFrame(mc, screen, event, now);
    }

    private static void captureFrame(Minecraft mc, PrototypeCameraScreen screen, RenderFrameEvent.Pre event, long now) {
        ensureTarget();
        RenderTarget mainTarget = mc.getMainRenderTarget();
        if (feedTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0) {
            return;
        }

        ClientLevel level = mc.level;
        Entity refEntity = mc.player;
        if (level == null || refEntity == null) {
            return;
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 lensPos = screen.getLensPosition();
        Direction facing = screen.getFacingDirection();
        int fov = screen.currentFov();
        boolean glow = screen.currentGlow();
        boolean nightVision = screen.currentNightVision();

        Matrix4f prevProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting prevSorting = RenderSystem.getVertexSorting();

        boolean appliedTempNightVision = false;
        List<Entity> tempGlowing = glow && SET_SHARED_FLAG != null ? new ArrayList<>() : List.of();

        capturing = true;
        try {
            if (nightVision && !mc.player.hasEffect(MobEffects.NIGHT_VISION)) {
                mc.player.getActiveEffectsMap().put(
                        MobEffects.NIGHT_VISION,
                        new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, false));
                appliedTempNightVision = true;
                mc.gameRenderer.lightTexture().tick();
            }
            mc.gameRenderer.lightTexture().updateLightTexture(partialTick);

            if (glow && SET_SHARED_FLAG != null) {
                for (Entity entity : level.entitiesForRendering()) {
                    if (!entity.isCurrentlyGlowing()) {
                        SET_SHARED_FLAG.invoke(entity, FLAG_GLOWING, true);
                        tempGlowing.add(entity);
                    }
                }
            }

            PROBE_CAMERA.configure(level, refEntity, lensPos, facing, partialTick);

            float renderDist = Math.max(32.0F, mc.options.getEffectiveRenderDistance() * 16.0F);
            Matrix4f proj = new Matrix4f().perspective(
                    (float) Math.toRadians(fov),
                    (float) FEED_W / (float) FEED_H,
                    0.05F,
                    renderDist * 4.0F);
            Matrix4f view = new Matrix4f().rotation(PROBE_CAMERA.rotation().conjugate(new Quaternionf()));

            mainTarget.bindWrite(true);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.setProjectionMatrix(proj, VertexSorting.DISTANCE_TO_ORIGIN);

            mc.levelRenderer.prepareCullFrustum(PROBE_CAMERA.getPosition(), view, proj);
            mc.levelRenderer.renderLevel(
                    event.getPartialTick(),
                    false,
                    PROBE_CAMERA,
                    mc.gameRenderer,
                    mc.gameRenderer.lightTexture(),
                    view,
                    proj);

            if (glow) {
                mc.levelRenderer.doEntityOutline();
                mainTarget.bindWrite(false);
            }

            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainTarget.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, feedTarget.frameBufferId);
            GL30.glBlitFramebuffer(
                    0, 0, mainTarget.width, mainTarget.height,
                    0, 0, FEED_W, FEED_H,
                    GL30.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

            hasValidFrame = true;
            lastCaptureNs = now;
            lastError = null;
        } catch (Throwable t) {
            hasValidFrame = false;
            lastError = t.getClass().getSimpleName() + ": " + String.valueOf(t.getMessage());
            if (!loggedError) {
                loggedError = true;
                LOGGER.warn("Failed to render Prototype ME Camera feed", t);
            }
        } finally {
            if (!tempGlowing.isEmpty() && SET_SHARED_FLAG != null) {
                for (Entity entity : tempGlowing) {
                    try {
                        SET_SHARED_FLAG.invoke(entity, FLAG_GLOWING, false);
                    } catch (Throwable ignored) {
                    }
                }
            }
            if (appliedTempNightVision && mc.player != null) {
                mc.player.getActiveEffectsMap().remove(MobEffects.NIGHT_VISION);
                mc.gameRenderer.lightTexture().tick();
                mc.gameRenderer.lightTexture().updateLightTexture(partialTick);
            }
            capturing = false;
            RenderSystem.setProjectionMatrix(prevProj, prevSorting);
            mainTarget.bindWrite(true);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            FogRenderer.setupNoFog();
            RenderSystem.enableCull();
        }
    }

    @Nullable
    private static Method resolveSetSharedFlag() {
        try {
            Method m = Entity.class.getDeclaredMethod("setSharedFlag", int.class, boolean.class);
            m.setAccessible(true);
            return m;
        } catch (Throwable t) {
            LOGGER.warn("Entity#setSharedFlag unavailable; camera glow toggle will degrade to no-op: {}",
                    t.toString());
            return null;
        }
    }

    private static void ensureTarget() {
        if (feedTarget == null) {
            feedTarget = new TextureTarget(FEED_W, FEED_H, false, Minecraft.ON_OSX);
            feedTarget.setClearColor(0.06F, 0.08F, 0.11F, 1.0F);
        }
    }

    /** 将离屏摄像头纹理画入指定屏幕矩形（处理 OpenGL 纹理 V 轴翻转）。 */
    public static void drawFeed(GuiGraphics guiGraphics, int x, int y, int w, int h) {
        if (feedTarget == null || !hasValidFrame) {
            return;
        }
        guiGraphics.flush();
        RenderSystem.setShaderTexture(0, feedTarget.getColorTextureId());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.disableBlend();
        Matrix4f matrix = guiGraphics.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(matrix, x, y, 0.0F).setUv(0.0F, 1.0F);
        bb.addVertex(matrix, x, y + h, 0.0F).setUv(0.0F, 0.0F);
        bb.addVertex(matrix, x + w, y + h, 0.0F).setUv(1.0F, 0.0F);
        bb.addVertex(matrix, x + w, y, 0.0F).setUv(1.0F, 1.0F);
        BufferUploader.drawWithShader(bb.buildOrThrow());
        RenderSystem.enableBlend();
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        invalidateFrame();
        if (feedTarget != null) {
            feedTarget.destroyBuffers();
            feedTarget = null;
        }
    }

    private static final class ProbeCamera extends Camera {

        void configure(ClientLevel level, Entity refEntity, Vec3 lensPos, Direction facing, float partialTick) {
            super.setup(level, refEntity, true, false, partialTick);
            float yaw;
            float pitch;
            switch (facing) {
                case SOUTH -> {
                    yaw = 0.0F;
                    pitch = 0.0F;
                }
                case WEST -> {
                    yaw = 90.0F;
                    pitch = 0.0F;
                }
                case NORTH -> {
                    yaw = 180.0F;
                    pitch = 0.0F;
                }
                case EAST -> {
                    yaw = -90.0F;
                    pitch = 0.0F;
                }
                case UP -> {
                    yaw = 0.0F;
                    pitch = -90.0F;
                }
                case DOWN -> {
                    yaw = 0.0F;
                    pitch = 90.0F;
                }
                default -> {
                    yaw = 180.0F;
                    pitch = 0.0F;
                }
            }
            this.setRotation(yaw, pitch, 0.0F);
            this.setPosition(lensPos);
        }
    }
}
