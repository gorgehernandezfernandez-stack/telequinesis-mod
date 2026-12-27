package com.telequinesis.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.telequinesis.client.LevelFx;
import com.telequinesis.entity.DebrisEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Bloque arrancado, dando vueltas. */
public class DebrisRenderer extends EntityRenderer<DebrisEntity> {
    public DebrisRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.45f;
    }

    @Override
    public void render(DebrisEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        ps.pushPose();
        if (e.getMode() == DebrisEntity.ORBIT && e.level() instanceof ClientLevel level) {
            Vec3 d = LevelFx.orbitPoint(level, e, pt).subtract(e.getPosition(pt));
            ps.translate(d.x, d.y, d.z);
        }
        ps.translate(0.0, 0.45, 0.0);
        float a = Mth.lerp(pt, e.spinO, e.spin) * Mth.DEG_TO_RAD;
        double k = e.getId() * 1.7;
        float ax = (float) Math.sin(k), ay = 0.7f, az = (float) Math.cos(k * 1.9);
        float n = Mth.sqrt(ax * ax + ay * ay + az * az);
        ps.mulPose(new Quaternionf().rotationAxis(a, ax / n, ay / n, az / n));
        ps.scale(0.9f, 0.9f, 0.9f);
        ps.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(e.getState(), ps, buffers, light, OverlayTexture.NO_OVERLAY);
        ps.popPose();
        super.render(e, yaw, pt, ps, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(DebrisEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
