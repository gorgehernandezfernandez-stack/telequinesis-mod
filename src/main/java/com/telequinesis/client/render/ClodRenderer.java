package com.telequinesis.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.telequinesis.entity.ClodEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

/** Dibuja el pedazo de terreno de una sola vez: solo las caras que quedaron por fuera, calculadas cuando aparece. */
public class ClodRenderer extends EntityRenderer<ClodEntity> {
    private record Face(BakedQuad quad, int x, int y, int z, float r, float g, float b) {}

    public ClodRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 1.4f;
    }

    private static List<Face> bake(ClodEntity e) {
        Minecraft mc = Minecraft.getInstance();
        Set<Long> solid = new HashSet<>();
        for (ClodEntity.Cell c : e.cells()) if (c.state().canOcclude()) solid.add(BlockPos.asLong(c.x(), c.y(), c.z()));
        List<Face> out = new ArrayList<>();
        BlockPos at = e.blockPosition();
        RandomSource rnd = RandomSource.create(42);
        for (ClodEntity.Cell c : e.cells()) {
            BlockState s = c.state();
            BakedModel m = mc.getBlockRenderer().getBlockModel(s);
            for (int k = 0; k <= 6; k++) {
                @Nullable Direction d = k == 6 ? null : Direction.values()[k];
                if (d != null && solid.contains(BlockPos.asLong(c.x() + d.getStepX(), c.y() + d.getStepY(), c.z() + d.getStepZ()))) continue;
                rnd.setSeed(42);
                for (BakedQuad q : m.getQuads(s, d, rnd, ModelData.EMPTY, null)) {
                    int tone = q.isTinted() ? mc.getBlockColors().getColor(s, e.level(), at, q.getTintIndex()) : -1;
                    float r = tone == -1 ? 1f : (tone >> 16 & 255) / 255f, g = tone == -1 ? 1f : (tone >> 8 & 255) / 255f, b = tone == -1 ? 1f : (tone & 255) / 255f;
                    out.add(new Face(q, c.x(), c.y(), c.z(), r, g, b));
                }
            }
        }
        return out;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void render(ClodEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buffers, int light) {
        if (e.cells().isEmpty()) return;
        if (e.baked == null) e.baked = bake(e);
        float t = e.tickCount + pt, in = Mth.clamp(t / 12f, 0f, 1f);
        // la luz de adentro de la tierra es cero: se toma la de arriba del pedazo
        int lit = LevelRenderer.getLightColor(e.level(), BlockPos.containing(e.getX(), e.getY() + 2.2, e.getZ()));
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        ps.pushPose();
        float sway = in * 4.5f;
        ps.translate(0, 1, 0);
        ps.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.061f) * sway + (float) (e.getZ() - e.zo) * 14f));
        ps.mulPose(Axis.ZP.rotationDegrees(Mth.cos(t * 0.053f) * sway - (float) (e.getX() - e.xo) * 14f));
        ps.translate(-0.5, -1, -0.5);
        for (Face f : (List<Face>) e.baked) {
            ps.pushPose();
            ps.translate(f.x, f.y, f.z);
            vc.putBulkData(ps.last(), f.quad, f.r, f.g, f.b, lit, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
        ps.popPose();
        super.render(e, yaw, pt, ps, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ClodEntity e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
