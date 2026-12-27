package com.telequinesis.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

/** Armadura que se dobla junto con el cuerpo. */
public class BendArmorModel<T extends LivingEntity> extends HumanoidModel<T> {
    final float[] bend = new float[4];
    boolean posed;
    private final LimbRender.Shape armR, armL, legR, legL;

    /** @param grow 1.0 para casco/peto/botas, 0.5 para pantalones. */
    public BendArmorModel(ModelPart root, float grow) {
        super(root);
        armR = LimbRender.Shape.arm(-3f, 4f, grow, 40, 16, 64, 32, false);
        armL = LimbRender.Shape.arm(-1f, 4f, grow, 40, 16, 64, 32, true);
        legR = LimbRender.Shape.leg(grow - 0.1f, 0, 16, 64, 32, false);
        legL = LimbRender.Shape.leg(grow - 0.1f, 0, 16, 64, 32, true);
    }

    @Override
    public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        if (!posed) {
            super.renderToBuffer(ps, vc, light, overlay, r, g, b, a);
            return;
        }
        ModelPart[] parts = {rightArm, leftArm, rightLeg, leftLeg};
        LimbRender.Shape[] shapes = {armR, armL, legR, legL};
        boolean[] shown = new boolean[4];
        for (int i = 0; i < 4; i++) {
            shown[i] = parts[i].visible;
            parts[i].visible = false;
        }
        super.renderToBuffer(ps, vc, light, overlay, r, g, b, a);
        for (int i = 0; i < 4; i++) {
            parts[i].visible = shown[i];
            if (shown[i]) LimbRender.draw(ps, vc, parts[i], shapes[i], bend[i], light, overlay, r, g, b, a);
        }
    }
}
