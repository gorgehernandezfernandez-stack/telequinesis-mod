package com.telequinesis.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.telequinesis.Telequinesis;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import com.telequinesis.fx.Palette;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** Energía que corre sobre la piel de quien está agarrado y, más tenue, de quien tiene el poder encendido. */
public class EnergyLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation TEXTURE = Telequinesis.id("textures/entity/energia.png");

    public EnergyLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbAmount, float pt, float age, float headYaw, float headPitch) {
        float amount = 0f;
        Palette pal = Palette.VIOLETA;
        Visuals.Held h = Visuals.held(entity);
        if (h != null) {
            amount = h.amount(pt) * (0.62f + 0.38f * h.crush(pt));
            pal = Palette.byId(h.palette());
        }
        PsiVisual v = Visuals.get(entity);
        if (v != null && v.active()) {
            float own = v.powerAmount(pt) * (0.20f + 0.22f * Math.max(v.holdAmount(pt), Math.max(v.shieldAmount(pt), v.turboAmount(pt))));
            if (own > amount) {
                amount = own;
                pal = v.palette();
            }
        }
        if (amount <= 0.01f || entity.isInvisible()) return;
        float t = entity.tickCount + pt;
        VertexConsumer vc = buffers.getBuffer(RenderType.energySwirl(TEXTURE, t * 0.006f % 1f, t * 0.011f % 1f));
        int c = pal.main;
        getParentModel().renderToBuffer(ps, vc, light, OverlayTexture.NO_OVERLAY,
                (c >> 16 & 255) / 255f * amount, (c >> 8 & 255) / 255f * amount, (c & 255) / 255f * amount, 1f);
    }
}
