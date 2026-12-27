package com.telequinesis.client.gore;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.telequinesis.Telequinesis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** Salpicaduras sobre la piel del jugador. Hay tres niveles, y se quitan con agua. */
public class BloodLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation[] LEVELS = {
            Telequinesis.id("textures/entity/manchado_1.png"), Telequinesis.id("textures/entity/manchado_2.png"), Telequinesis.id("textures/entity/manchado_3.png")};

    public BloodLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    /** Textura para esa cantidad, o null si está limpio. */
    public static ResourceLocation texture(float dirty) {
        return dirty < 0.05f ? null : LEVELS[dirty < 0.35f ? 0 : dirty < 0.68f ? 1 : 2];
    }

    /** Transparencia: aparece y se borra poco a poco. */
    public static float alpha(float dirty) {
        return Math.min(1f, dirty * 5f);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbAmount, float pt, float age, float headYaw, float headPitch) {
        float d = GoreEngine.dirty(entity);
        ResourceLocation t = texture(d);
        if (t == null || entity.isInvisible()) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(t));
        getParentModel().renderToBuffer(ps, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha(d));
    }
}
