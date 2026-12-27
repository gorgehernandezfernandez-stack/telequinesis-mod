package com.telequinesis.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.telequinesis.anim.Rig;
import com.telequinesis.client.gore.BloodLayer;
import com.telequinesis.client.gore.GoreEngine;
import com.telequinesis.client.model.LimbRender;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerModelPart;

/** Tus propios brazos animados en primera persona. */
public final class FirstPersonArms {
    /** Altura de los ojos sobre el cuello, en píxeles del modelo. */
    private static final float EYE = 3.63f;
    private static final float LIFT = -0.03f, REACH = 0.17f;

    private FirstPersonArms() {}

    /** Punto del modelo en coordenadas de cámara (x derecha, y arriba, z hacia atrás). */
    static double[] toCamera(float[] m) {
        return new double[]{-m[0] / 16.0 * Rig.SCALE, -(m[1] + EYE) / 16.0 * Rig.SCALE + LIFT, m[2] / 16.0 * Rig.SCALE - REACH};
    }

    static void render(PoseStack ps, MultiBufferSource buffers, int light, LocalPlayer p, PsiVisual v, float pt, boolean left) {
        v.poseHands(p, pt);
        Rig rig = v.handsRig;
        float in = v.powerAmount(pt);
        ps.pushPose();
        // al encender el poder, los brazos suben a la vista
        ps.translate(0f, LIFT - (1f - in) * 0.55f, -REACH);
        ps.scale(-Rig.SCALE, -Rig.SCALE, Rig.SCALE);
        ps.translate(0f, EYE / 16f, 0f);
        boolean slim = "slim".equals(p.getModelName());
        ResourceLocation skin = p.getSkinTextureLocation();
        float dirty = GoreEngine.dirty(p);
        arm(ps, buffers, light, skin, slim, true, rig, p.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE), dirty);
        if (left) arm(ps, buffers, light, skin, slim, false, rig, p.isModelPartShown(PlayerModelPart.LEFT_SLEEVE), dirty);
        ps.popPose();
    }

    private static void arm(PoseStack ps, MultiBufferSource buffers, int light, ResourceLocation skin, boolean slim, boolean right, Rig rig, boolean sleeve, float dirty) {
        int i = right ? Rig.RARM : Rig.LARM;
        float w = slim ? 3f : 4f, x = right ? (slim ? -2f : -3f) : -1f;
        ps.pushPose();
        ps.translate((rig.pos[i][0] + rig.off[0]) / 16f, (rig.pos[i][1] + rig.off[1]) / 16f, (rig.pos[i][2] + rig.off[2]) / 16f);
        ps.mulPose(Axis.ZP.rotation(rig.rot[i][2]));
        ps.mulPose(Axis.YP.rotation(rig.rot[i][1]));
        ps.mulPose(Axis.XP.rotation(rig.rot[i][0]));
        float bend = rig.bend[right ? 0 : 1];
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(skin));
        LimbRender.emit(ps, solid, LimbRender.Shape.arm(x, w, 0f, right ? 40 : 32, right ? 16 : 48, 64, 64, false), bend, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        if (sleeve) {
            VertexConsumer over = buffers.getBuffer(RenderType.entityTranslucent(skin));
            LimbRender.emit(ps, over, LimbRender.Shape.arm(x, w, 0.25f, right ? 40 : 48, right ? 32 : 48, 64, 64, false), bend, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        }
        ResourceLocation stain = BloodLayer.texture(dirty);
        if (stain != null) {
            VertexConsumer red = buffers.getBuffer(RenderType.entityTranslucent(stain));
            LimbRender.emit(ps, red, LimbRender.Shape.arm(x, w, sleeve ? 0.27f : 0.02f, right ? 40 : 32, right ? 16 : 48, 64, 64, false), bend, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, BloodLayer.alpha(dirty));
        }
        ps.popPose();
    }
}
