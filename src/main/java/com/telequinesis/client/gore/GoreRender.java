package com.telequinesis.client.gore;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.telequinesis.Telequinesis;
import com.telequinesis.core.Blood;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Dibuja pedazos, manchas y gotas con la luz real del mundo. */
public final class GoreRender {
    private static final ResourceLocation ATLAS = Telequinesis.id("textures/fx/sangre.png");
    private static final BufferBuilder STAINS = new BufferBuilder(1 << 16), DROPS = new BufferBuilder(1 << 16);

    private record Strand(Vec3 a, Vec3 b, float sag, float width, Blood kind) {}

    private static final List<Strand> STRANDS = new ArrayList<>();

    private GoreRender() {}

    static void strand(Vec3 a, Vec3 b, float sag, float width, Blood kind) {
        if (STRANDS.size() < 400) STRANDS.add(new Strand(a, b, sag, width, kind));
    }

    public static void render(PoseStack ps, Camera camera, float pt) {
        boolean drops = Drops.count() > 0 || !STRANDS.isEmpty();
        if (!drops && Stains.count() == 0 && GoreEngine.PIECES.isEmpty() && GoreEngine.HEARTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = camera.getPosition();
        Matrix4f m = ps.last().pose();

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (GoreEngine.Heart h : GoreEngine.HEARTS) h.render(ps, buffers, cam, pt);
        for (Piece p : GoreEngine.PIECES) p.render(ps, buffers, cam, pt);
        buffers.endBatch();

        mc.gameRenderer.lightTexture().turnOnLightLayer();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (Stains.count() > 0) {
            STAINS.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            Stains.render(STAINS, m, cam, pt);
            RenderSystem.depthMask(false);
            // pegadas al bloque sin parpadear a lo lejos
            RenderSystem.polygonOffset(-1f, -10f);
            RenderSystem.enablePolygonOffset();
            draw(STAINS);
            RenderSystem.polygonOffset(0f, 0f);
            RenderSystem.disablePolygonOffset();
            RenderSystem.depthMask(true);
        }
        if (drops) {
            DROPS.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            Drops.render(DROPS, m, cam, pt);
            for (Strand s : STRANDS) hang(m, cam, s);
            draw(DROPS);
        }
        STRANDS.clear();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        mc.gameRenderer.lightTexture().turnOffLightLayer();
    }

    /** Hebra colgante en cuatro tramos, más delgada al centro. */
    private static void hang(Matrix4f m, Vec3 cam, Strand s) {
        float u = ((Stains.DROP & 3) + 0.5f) * 0.25f, v = ((Stains.DROP >> 2) + 0.5f) * 0.25f;
        int rgb = s.kind.fresh, light = s.kind == Blood.LAVA ? 0xF000F0 : LevelRenderer.getLightColor(Minecraft.getInstance().level, BlockPos.containing(s.a));
        Vec3 last = null;
        float lw = 0;
        for (int i = 0; i <= 4; i++) {
            float t = i / 4f, mid = 4 * t * (1 - t);
            Vec3 p = s.a.lerp(s.b, t).add(0, -s.sag * mid, 0).subtract(cam);
            float w = s.width * (1 - 0.6f * mid);
            if (last != null) {
                Drops.ribbon(DROPS, m, (float) last.x, (float) last.y, (float) last.z, lw, (float) p.x, (float) p.y, (float) p.z, w, u, v, rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, light);
            }
            last = p;
            lw = w;
        }
    }

    private static void draw(BufferBuilder b) {
        BufferBuilder.RenderedBuffer done = b.endOrDiscardIfEmpty();
        if (done == null) return;
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.setShader(GameRenderer::getParticleShader);
        RenderSystem.setShaderTexture(0, ATLAS);
        BufferUploader.drawWithShader(done);
    }
}
