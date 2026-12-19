package com.cheesexiaolv.monitornet.Parts;

import com.cheesexiaolv.monitornet.AeMonitorNet;

import net.minecraft.resources.ResourceLocation;

import appeng.api.parts.IPartCollisionHelper;
import appeng.api.parts.IPartItem;
import appeng.api.parts.IPartModel;
import appeng.api.util.AECableType;
import appeng.parts.AEBasePart;
import appeng.parts.PartModel;

/**
 * ME 干扰器（线缆组件占位注册）。
 *
 * <p>目前仅完成物品、模型、碰撞箱与供电状态外观注册，具体干扰功能待后续设计定案后实现。
 */
public class MEJammerPart extends AEBasePart {

    public static final ResourceLocation MODEL_OFF =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "part/me_jammer_off");
    public static final ResourceLocation MODEL_ON =
            ResourceLocation.fromNamespaceAndPath(AeMonitorNet.MODID, "part/me_jammer_on");

    public static final IPartModel MODELS_OFF = new PartModel(MODEL_OFF);
    public static final IPartModel MODELS_ON = new PartModel(MODEL_ON);

    public MEJammerPart(IPartItem<?> partItem) {
        super(partItem);
        getMainNode().setIdlePowerUsage(0.0);
    }

    @Override
    protected boolean shouldSendPowerStateToClient() {
        return true;
    }

    @Override
    public void getBoxes(IPartCollisionHelper bch) {
        // AE2 BusCollisionHelper 的局部 Z 轴指向部件面外侧（世界 Z = 16 - modelZ），
        // 与 me_jammer_on.json（collar 4..6 / body 2..4 / emitter 0..2）逐像素对齐
        bch.addBox(5, 5, 10, 11, 11, 12);
        bch.addBox(4, 4, 12, 12, 12, 14);
        bch.addBox(4, 6, 14, 12, 10, 16);
    }

    @Override
    public float getCableConnectionLength(AECableType cable) {
        return 6.0F;
    }

    @Override
    public IPartModel getStaticModels() {
        return isPowered() ? MODELS_ON : MODELS_OFF;
    }
}
