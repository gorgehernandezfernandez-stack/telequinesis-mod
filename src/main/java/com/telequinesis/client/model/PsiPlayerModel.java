package com.telequinesis.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.telequinesis.anim.LimbMesh;
import com.telequinesis.anim.Rig;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * El modelo del jugador con las animaciones del poder. Si el poder está apagado se comporta
 * exactamente igual que el de siempre; encendido, mezcla la pose propia y dobla codos y rodillas.
 */
public class PsiPlayerModel extends PlayerModel<AbstractClientPlayer> {
    private final LimbRender.Shape armR, armL, sleeveR, sleeveL;
    private static final LimbRender.Shape LEG_R = LimbRender.Shape.leg(0f, 0, 16, 64, 64, false);
    private static final LimbRender.Shape LEG_L = LimbRender.Shape.leg(0f, 16, 48, 64, 64, false);
    private static final LimbRender.Shape PANTS_R = LimbRender.Shape.leg(0.25f, 0, 32, 64, 64, false);
    private static final LimbRender.Shape PANTS_L = LimbRender.Shape.leg(0.25f, 0, 48, 64, 64, false);

    /** Dobleces en este cuadro: brazo der., brazo izq., pierna der., pierna izq. */
    final float[] bend = new float[4];
    boolean posed;

    public PsiPlayerModel(ModelPart root, boolean slim) {
        super(root, slim);
        float w = slim ? 3f : 4f, xr = slim ? -2f : -3f;
        armR = LimbRender.Shape.arm(xr, w, 0f, 40, 16, 64, 64, false);
        armL = LimbRender.Shape.arm(-1f, w, 0f, 32, 48, 64, 64, false);
        sleeveR = LimbRender.Shape.arm(xr, w, 0.25f, 40, 32, 64, 64, false);
        sleeveL = LimbRender.Shape.arm(-1f, w, 0.25f, 48, 48, 64, 64, false);
    }

    @Override
    public void setupAnim(AbstractClientPlayer player, float limbSwing, float limbAmount, float age, float headYaw, float headPitch) {
        // el juego no reinicia estos valores porque normalmente nadie los toca
        body.x = body.z = body.zRot = 0f;
        head.x = head.z = head.zRot = 0f;
        rightLeg.x = -1.9f;
        leftLeg.x = 1.9f;
        posed = false;
        super.setupAnim(player, limbSwing, limbAmount, age, headYaw, headPitch);

        PsiVisual v = Visuals.get(player);
        if (v == null || !v.isPosing()) return;
        float w = v.poseWeight();
        if (w <= 0.001f) return;
        posed = true;
        Rig rig = v.rig;
        apply(head, rig, Rig.HEAD, w);
        apply(body, rig, Rig.BODY, w);
        float arms = v.armWeight();
        apply(rightArm, rig, Rig.RARM, arms);
        apply(leftArm, rig, Rig.LARM, arms);
        apply(rightLeg, rig, Rig.RLEG, w);
        apply(leftLeg, rig, Rig.LLEG, w);
        for (int i = 0; i < 4; i++) bend[i] = rig.bend[i] * (i < 2 ? arms : w);

        hat.copyFrom(head);
        jacket.copyFrom(body);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
        rightPants.copyFrom(rightLeg);
        leftPants.copyFrom(leftLeg);
    }

    private static void apply(ModelPart part, Rig rig, int i, float w) {
        float[] p = rig.pos[i], r = rig.rot[i];
        part.x = Mth.lerp(w, part.x, p[0]);
        part.y = Mth.lerp(w, part.y, p[1]);
        part.z = Mth.lerp(w, part.z, p[2]);
        part.xRot = turn(part.xRot, r[0], w);
        part.yRot = turn(part.yRot, r[1], w);
        part.zRot = turn(part.zRot, r[2], w);
    }

    private static float turn(float a, float b, float w) {
        if (w >= 0.999f) return b;
        float d = b - a;
        while (d > Mth.PI) d -= Mth.TWO_PI;
        while (d < -Mth.PI) d += Mth.TWO_PI;
        return a + d * w;
    }

    @Override
    public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        if (!posed) {
            super.renderToBuffer(ps, vc, light, overlay, r, g, b, a);
            return;
        }
        ModelPart[] parts = {rightArm, leftArm, rightLeg, leftLeg, rightSleeve, leftSleeve, rightPants, leftPants};
        LimbRender.Shape[] shapes = {armR, armL, LEG_R, LEG_L, sleeveR, sleeveL, PANTS_R, PANTS_L};
        boolean[] shown = new boolean[parts.length];
        for (int i = 0; i < parts.length; i++) {
            shown[i] = parts[i].visible;
            parts[i].visible = false;
        }
        super.renderToBuffer(ps, vc, light, overlay, r, g, b, a);
        for (int i = 0; i < parts.length; i++) {
            parts[i].visible = shown[i];
            if (shown[i]) LimbRender.draw(ps, vc, parts[i], shapes[i], bend[i & 3], light, overlay, r, g, b, a);
        }
    }

    /** Lo que se lleva en la mano sigue al antebrazo doblado. */
    @Override
    public void translateToHand(HumanoidArm arm, PoseStack ps) {
        super.translateToHand(arm, ps);
        if (!posed) return;
        float b = bend[arm == HumanoidArm.RIGHT ? 0 : 1];
        if (Math.abs(b) < 1.0e-3f) return;
        float[] t = new float[3];
        LimbMesh.tip(Rig.ELBOW, b, t);
        ps.translate(0f, t[1] / 16f, t[2] / 16f);
        ps.mulPose(Axis.XP.rotation(b));
        ps.translate(0f, -t[0] / 16f, 0f);
    }

    /** La armadura copia la pose y también los dobleces. */
    @Override
    public void copyPropertiesTo(HumanoidModel<AbstractClientPlayer> other) {
        super.copyPropertiesTo(other);
        if (other instanceof BendArmorModel<?> armor) {
            armor.posed = posed;
            System.arraycopy(bend, 0, armor.bend, 0, 4);
        }
    }
}
