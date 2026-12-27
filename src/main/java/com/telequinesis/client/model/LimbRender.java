package com.telequinesis.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.telequinesis.anim.LimbMesh;
import com.telequinesis.anim.Rig;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Pasa la malla doblada de {@link LimbMesh} a los búferes de Minecraft. */
public final class LimbRender {
    private LimbRender() {}

    /** Medidas y textura de una extremidad. */
    public record Shape(float x, float y, float z, float w, float h, float d, float grow, int u, int v, float texW, float texH, boolean mirror, float joint) {
        public static Shape arm(float x, float w, float grow, int u, int v, float texW, float texH, boolean mirror) {
            return new Shape(x, -2f, -2f, w, 12f, 4f, grow, u, v, texW, texH, mirror, Rig.ELBOW);
        }

        public static Shape leg(float grow, int u, int v, float texW, float texH, boolean mirror) {
            return new Shape(-2f, 0f, -2f, 4f, 12f, 4f, grow, u, v, texW, texH, mirror, Rig.KNEE);
        }
    }

    public static void draw(PoseStack ps, VertexConsumer vc, ModelPart part, Shape s, float bend, int light, int overlay, float r, float g, float b, float a) {
        ps.pushPose();
        part.translateAndRotate(ps);
        emit(ps, vc, s, bend, light, overlay, r, g, b, a);
        ps.popPose();
    }

    public static void emit(PoseStack ps, VertexConsumer vc, Shape s, float bend, int light, int overlay, float r, float g, float b, float a) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        LimbMesh.emit((x, y, z, u, v, nx, ny, nz) ->
                        vc.vertex(m, x / 16f, y / 16f, z / 16f).color(r, g, b, a).uv(u, v).overlayCoords(overlay).uv2(light).normal(n, nx, ny, nz).endVertex(),
                s.x, s.y, s.z, s.w, s.h, s.d, s.grow, s.u, s.v, s.texW, s.texH, s.mirror, s.joint, bend);
    }
}
