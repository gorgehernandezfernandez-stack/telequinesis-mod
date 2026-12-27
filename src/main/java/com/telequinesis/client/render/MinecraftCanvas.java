package com.telequinesis.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.telequinesis.Telequinesis;
import com.telequinesis.fx.FxCanvas;
import com.telequinesis.fx.V3;
import java.util.function.Supplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.RenderTypeHelper;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Dibuja los efectos dentro del mundo: seis capas, de lo opaco a la luz. */
public final class MinecraftCanvas extends FxCanvas {
    private static final ResourceLocation ATLAS = Telequinesis.id("textures/fx/atlas.png");

    private final BufferBuilder core = new BufferBuilder(1 << 13);
    private final BufferBuilder pebbles = new BufferBuilder(1 << 17);
    private final BufferBuilder smoke = new BufferBuilder(1 << 13);
    private final BufferBuilder solid = new BufferBuilder(1 << 12);
    private final BufferBuilder glow = new BufferBuilder(1 << 17);
    private final BufferBuilder sprite = new BufferBuilder(1 << 15);
    private final Lens lens = new Lens();

    /** Dónde quedó cada textura de metal dentro de la hoja grande de bloques: esquina y tamaño. */
    private static final ResourceLocation[] SHEET = {Telequinesis.id("block/acero"), Telequinesis.id("block/filo"), Telequinesis.id("block/placa"), Telequinesis.id("block/escoria")};
    private final float[] u0 = new float[4], du = new float[4], v0 = new float[4], dv = new float[4];

    private PoseStack stack;
    private Matrix4f pose;
    private MultiBufferSource.BufferSource blocks;
    private boolean anyBlock;

    public void begin(PoseStack ps, Camera camera, float time) {
        this.stack = ps;
        this.pose = ps.last().pose();
        this.time = time;
        Vec3 c = camera.getPosition();
        cam = new V3(c.x, c.y, c.z);
        fwd = v(camera.getLookVector());
        up = v(camera.getUpVector());
        right = v(camera.getLeftVector()).mul(-1);
        blocks = Minecraft.getInstance().renderBuffers().bufferSource();
        anyBlock = false;
        for (int i = 0; i < SHEET.length; i++) {
            TextureAtlasSprite s = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(SHEET[i]);
            u0[i] = s.getU0();
            v0[i] = s.getV0();
            du[i] = s.getU1() - s.getU0();
            dv[i] = s.getV1() - s.getV0();
        }
        lens.begin();
        core.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        pebbles.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        smoke.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        solid.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        glow.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        sprite.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    public void end() {
        if (anyBlock) blocks.endBatch();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();

        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        draw(core, GameRenderer::getPositionColorShader, null);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        draw(pebbles, GameRenderer::getPositionTexColorShader, TextureAtlas.LOCATION_BLOCKS);

        // primero se dobla lo que ya está dibujado; el polvo y la luz van encima
        lens.draw(pose);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        draw(smoke, GameRenderer::getPositionTexColorShader, ATLAS);
        draw(solid, GameRenderer::getPositionColorShader, null);
        // la luz se suma: nunca oscurece y no hace falta ordenar
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        draw(glow, GameRenderer::getPositionColorShader, null);
        draw(sprite, GameRenderer::getPositionTexColorShader, ATLAS);

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    private static void draw(BufferBuilder buf, Supplier<ShaderInstance> shader, ResourceLocation texture) {
        BufferBuilder.RenderedBuffer done = buf.endOrDiscardIfEmpty();
        if (done == null) return;
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.setShader(shader);
        if (texture != null) RenderSystem.setShaderTexture(0, texture);
        BufferUploader.drawWithShader(done);
    }

    private static V3 v(Vector3f f) {
        return new V3(f.x(), f.y(), f.z());
    }

    private static int alpha(float a) {
        return a <= 0f ? 0 : (a >= 1f ? 255 : (int) (a * 255f + 0.5f));
    }

    private void color(BufferBuilder b, double x, double y, double z, int rgb, float a) {
        b.vertex(pose, (float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha(a)).endVertex();
    }

    private void tex(BufferBuilder b, double x, double y, double z, float u, float v, int rgb, float a) {
        b.vertex(pose, (float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).uv(u, v).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha(a)).endVertex();
    }

    @Override
    public void core(double x, double y, double z, int rgb) { color(core, x, y, z, rgb, 1f); }

    @Override
    public void solid(double x, double y, double z, int rgb, float a) { color(solid, x, y, z, rgb, a); }

    @Override
    public void glow(double x, double y, double z, int rgb, float a) { color(glow, x, y, z, rgb, a); }

    @Override
    public void smoke(double x, double y, double z, float u, float v, int rgb, float a) { tex(smoke, x, y, z, u, v, rgb, a); }

    @Override
    public void sprite(double x, double y, double z, float u, float v, int rgb, float a) { tex(sprite, x, y, z, u, v, rgb, a); }

    @Override
    public void metal(double x, double y, double z, float u, float v, int sheet, int rgb, float a) {
        tex(pebbles, x, y, z, u0[sheet] + du[sheet] * u, v0[sheet] + dv[sheet] * v, rgb, a);
    }

    @Override
    public void lens(V3 p, V3 q, float a) {
        lens.add((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z), (float) (q.x - cam.x), (float) (q.y - cam.y), (float) (q.z - cam.z), a);
    }

    @Override
    public void spike(V3 base, double top, double wide, double turn, int material, float light, float wet, int stain) {
        TextureAtlasSprite icon = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(Block.stateById(material));
        int rows = 7;
        double u0 = icon.getU0(), du = icon.getU1() - icon.getU0(), v0 = icon.getV0(), dv = icon.getV1() - icon.getV0();
        double[][] prev = null;
        for (int j = 0; j <= rows; j++) {
            double t = j / (double) rows, w = wide * Math.pow(1 - t, 0.85), y = top * t;
            // torcida y dispareja, como roca partida
            double lean = Math.sin(turn * 3) * 0.10 * t * t * top, side = Math.cos(turn * 5) * 0.10 * t * t * top;
            double[][] now = new double[5][];
            for (int k = 0; k <= 4; k++) {
                double a = turn + k * Math.PI / 2 + 0.18 * Math.sin(j * 1.9 + turn), q = w * (1 + 0.16 * Math.sin(j * 2.7 + (k & 3) * 2.1 + turn));
                now[k] = new double[]{base.x + Math.cos(a) * q + lean, base.y + y, base.z + Math.sin(a) * q + side};
            }
            if (prev != null) {
                double tv0 = v0 + dv * (((j - 1) * 0.45) % 0.55), tv1 = tv0 + dv * 0.44;
                for (int k = 0; k < 4; k++) {
                    double mid = turn + k * Math.PI / 2 + Math.PI / 4;
                    float s = light * (float) (0.72 + 0.20 * Math.cos(mid) + 0.10 * Math.sin(mid)) * (0.80f + 0.20f * (float) t);
                    // la sangre escurre de la punta hacia abajo, más en unas caras que en otras
                    double run = 0.45 + 0.25 * Math.sin(k * 2.3 + turn);
                    int c0 = wetColor(s, (float) clamp01((t - 1.0 / rows - (1 - run)) * 2.4) * wet, stain), c1 = wetColor(s, (float) clamp01((t - (1 - run)) * 2.4) * wet, stain);
                    corner(prev[k], u0, tv1, c0);
                    corner(prev[k + 1], u0 + du, tv1, c0);
                    corner(now[k + 1], u0 + du, tv0, c1);
                    corner(now[k], u0, tv0, c1);
                }
            }
            prev = now;
        }
    }

    private static double clamp01(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    private static int wetColor(float light, float wet, int stain) {
        int g = clamp(light);
        return com.telequinesis.fx.Palette.mix(g << 16 | g << 8 | g, com.telequinesis.fx.Palette.mix(0, stain, light), wet * 0.86f);
    }

    private void corner(double[] p, double u, double v, int rgb) {
        pebbles.vertex(pose, (float) (p[0] - cam.x), (float) (p[1] - cam.y), (float) (p[2] - cam.z)).uv((float) u, (float) v).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).endVertex();
    }

    private static final float[][] NORMAL = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};

    @Override
    public void cube(V3 p, float half, float ax, float ay, float az, int material, float light) {
        BlockState state = Block.stateById(material);
        if (half > 0.4f) {
            // bloque completo: se usa su modelo real
            Minecraft mc = Minecraft.getInstance();
            BlockPos at = BlockPos.containing(p.x, p.y, p.z);
            int packed = mc.level == null ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(mc.level, at.above());
            stack.pushPose();
            stack.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
            stack.mulPose(Axis.ZP.rotation(az));
            stack.mulPose(Axis.YP.rotation(ay));
            stack.mulPose(Axis.XP.rotation(ax));
            float s = half * 2f;
            stack.scale(s, s, s);
            stack.translate(-0.5f, -0.5f, -0.5f);
            // igual que lo dibuja el juego, pero con el verde del lugar y no uno genérico
            BakedModel model = mc.getBlockRenderer().getBlockModel(state);
            int tone = mc.getBlockColors().getColor(state, mc.level, at, 0);
            float r = tone == -1 ? 1f : (tone >> 16 & 255) / 255f, g = tone == -1 ? 1f : (tone >> 8 & 255) / 255f, b = tone == -1 ? 1f : (tone & 255) / 255f;
            for (RenderType t : model.getRenderTypes(state, RandomSource.create(42L), ModelData.EMPTY)) {
                mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), blocks.getBuffer(RenderTypeHelper.getEntityRenderType(t, false)), state, model, r, g, b, packed, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, t);
            }
            stack.popPose();
            anyBlock = true;
            return;
        }
        TextureAtlasSprite icon = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state);
        int tint = state.is(Blocks.GRASS_BLOCK) ? -1 : Minecraft.getInstance().getBlockColors().getColor(state, null, null, 0);
        float tr = 1f, tg = 1f, tb = 1f;
        if (tint != -1) {
            tr = (tint >> 16 & 255) / 255f;
            tg = (tint >> 8 & 255) / 255f;
            tb = (tint & 255) / 255f;
        }
        // cada piedrita usa un pedazo distinto de la textura
        float shift = (material * 7 % 9) / 16f;
        float u0 = icon.getU0() + (icon.getU1() - icon.getU0()) * shift, u1 = u0 + (icon.getU1() - icon.getU0()) * 0.4f;
        float v0 = icon.getV0() + (icon.getV1() - icon.getV0()) * shift, v1 = v0 + (icon.getV1() - icon.getV0()) * 0.4f;
        Quaternionf q = new Quaternionf().rotationZYX(az, ay, ax);
        Vector3f n = new Vector3f(), c = new Vector3f();
        for (float[] f : NORMAL) {
            n.set(f[0], f[1], f[2]).rotate(q);
            float shade = light * (0.70f + 0.30f * n.y() + 0.08f * Math.abs(n.x()));
            int r = clamp(shade * tr), g = clamp(shade * tg), b = clamp(shade * tb);
            float sx = f[1] != 0 ? 1 : 0, sy = f[1] != 0 ? 0 : 1;
            float tx = f[1] * 0 - f[2] * sy, ty = f[2] * sx, tz = f[0] * sy - f[1] * sx;
            for (int k = 0; k < 4; k++) {
                float a = k == 0 || k == 3 ? -1 : 1, w = k < 2 ? -1 : 1;
                c.set((f[0] + sx * a + tx * w) * half, (f[1] + sy * a + ty * w) * half, (f[2] + tz * w) * half).rotate(q);
                pebbles.vertex(pose, (float) (p.x - cam.x) + c.x(), (float) (p.y - cam.y) + c.y(), (float) (p.z - cam.z) + c.z())
                        .uv(a < 0 ? u0 : u1, w < 0 ? v0 : v1).color(r, g, b, 255).endVertex();
            }
        }
    }

    private static int clamp(float v) {
        return Math.max(0, Math.min(255, (int) (v * 255f)));
    }
}
