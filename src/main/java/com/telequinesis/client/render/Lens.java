package com.telequinesis.client.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.telequinesis.Config;
import com.telequinesis.Telequinesis;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.ModList;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Deforma el aire de verdad: copia lo que ya se dibujó y lo vuelve a poner corrido.
 * Usa solo el programa de sombreado normal del juego, así que no depende de extras.
 */
final class Lens {
    private static final int STRIDE = 7;

    private float[] data = new float[STRIDE * 4096];
    private int n;
    private TextureTarget copy;
    private boolean broken;
    private final BufferBuilder buffer = new BufferBuilder(1 << 16);

    private static Method shadersOn;
    private static Object iris;
    private static boolean looked;

    void begin() {
        n = 0;
    }

    /** Posición relativa a la cámara, y de dónde se toma la imagen. */
    void add(float x, float y, float z, float qx, float qy, float qz, float a) {
        if (broken) return;
        if ((n + 1) * STRIDE > data.length) data = java.util.Arrays.copyOf(data, data.length * 2);
        int k = n++ * STRIDE;
        data[k] = x;
        data[k + 1] = y;
        data[k + 2] = z;
        data[k + 3] = qx;
        data[k + 4] = qy;
        data[k + 5] = qz;
        data[k + 6] = a;
    }

    void draw(Matrix4f pose) {
        if (n < 4 || broken || !Config.AIR_WARP.get() || shaderPack()) return;
        try {
            Matrix4f m = new Matrix4f(RenderSystem.getProjectionMatrix()).mul(pose);
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            Vector4f[] p = {new Vector4f(), new Vector4f(), new Vector4f(), new Vector4f()}, q = {new Vector4f(), new Vector4f(), new Vector4f(), new Vector4f()};
            for (int i = 0; i + 3 < n; i += 4) {
                boolean behind = false;
                for (int k = 0; k < 4; k++) {
                    int o = (i + k) * STRIDE;
                    m.transform(p[k].set(data[o], data[o + 1], data[o + 2], 1f));
                    m.transform(q[k].set(data[o + 3], data[o + 4], data[o + 5], 1f));
                    if (p[k].w < 0.06f) behind = true;
                }
                if (behind) continue;
                for (int k = 0; k < 4; k++) {
                    Vector4f a = p[k], b = q[k].w < 0.06f ? a : q[k];
                    float u = Mth.clamp(b.x / b.w * 0.5f + 0.5f, 0.002f, 0.998f), v = Mth.clamp(b.y / b.w * 0.5f + 0.5f, 0.002f, 0.998f);
                    int al = Mth.clamp((int) (data[(i + k) * STRIDE + 6] * 255f), 0, 255);
                    buffer.vertex(a.x / a.w, a.y / a.w, a.z / a.w).uv(u, v).color(255, 255, 255, al).endVertex();
                }
            }
            BufferBuilder.RenderedBuffer done = buffer.endOrDiscardIfEmpty();
            if (done == null) return;
            grab();
            RenderSystem.backupProjectionMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.DISTANCE_TO_ORIGIN);
            PoseStack view = RenderSystem.getModelViewStack();
            view.pushPose();
            view.setIdentity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, copy.getColorTextureId());
            BufferUploader.drawWithShader(done);
            view.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
        } catch (RuntimeException e) {
            // en una tarjeta que no lo aguante, el resto de los efectos sigue funcionando
            broken = true;
            Telequinesis.LOG.warn("No se pudo deformar el aire; se apaga ese efecto", e);
        }
    }

    /** Copia lo que hay en pantalla hasta este momento. */
    private void grab() {
        int from = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int w = Minecraft.getInstance().getMainRenderTarget().width, h = Minecraft.getInstance().getMainRenderTarget().height;
        if (copy == null) {
            copy = new TextureTarget(w, h, false, Minecraft.ON_OSX);
            copy.setFilterMode(GL11.GL_LINEAR);
        } else if (copy.width != w || copy.height != h) {
            copy.resize(w, h, Minecraft.ON_OSX);
            copy.setFilterMode(GL11.GL_LINEAR);
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, from);
    }

    /** Con un paquete de shaders la imagen final todavía no existe en este punto, así que no se deforma. */
    private static boolean shaderPack() {
        if (!looked) {
            looked = true;
            if (ModList.get().isLoaded("oculus") || ModList.get().isLoaded("iris")) {
                try {
                    Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    iris = c.getMethod("getInstance").invoke(null);
                    shadersOn = c.getMethod("isShaderPackInUse");
                } catch (ReflectiveOperationException | LinkageError e) {
                    shadersOn = null;
                }
            }
        }
        if (shadersOn == null) return false;
        try {
            return (Boolean) shadersOn.invoke(iris);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
