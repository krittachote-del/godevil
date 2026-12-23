package com.evilgod.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

/** Small batched renderer: solid shaded geometry, textured sprites and additive glow. */
public class Draw {
    private static final BufferBuilder SOLID = new BufferBuilder(1 << 20);
    private static final BufferBuilder GLOW = new BufferBuilder(1 << 19);
    private static final List<Runnable> SPRITES = new ArrayList<>();

    public static void begin() {
        SOLID.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        GLOW.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    public static void flush(boolean writeDepth) {
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.depthMask(writeDepth);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(SOLID.end());
        RenderSystem.depthMask(false);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        SPRITES.forEach(Runnable::run);
        SPRITES.clear();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(GLOW.end());
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void v(BufferBuilder b, Matrix4f m, float x, float y, float z, int argb) {
        b.vertex(m, x, y, z).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).endVertex();
    }

    public static void quad(PoseStack p, boolean glow, int argb, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
        BufferBuilder buf = glow ? GLOW : SOLID;
        Matrix4f m = p.last().pose();
        v(buf, m, a.x, a.y, a.z, argb);
        v(buf, m, b.x, b.y, b.z, argb);
        v(buf, m, c.x, c.y, c.z, argb);
        v(buf, m, d.x, d.y, d.z, argb);
    }

    public static Vector3f at(double x, double y, double z) { return new Vector3f((float) x, (float) y, (float) z); }

    private static int shade(int argb, float k) {
        return argb & 0xFF000000 | (int) ((argb >> 16 & 255) * k) << 16 | (int) ((argb >> 8 & 255) * k) << 8 | (int) ((argb & 255) * k);
    }

    public static void box(PoseStack p, boolean glow, int argb, float x0, float y0, float z0, float x1, float y1, float z1) {
        Vector3f a = at(x0, y0, z0), b = at(x1, y0, z0), c = at(x1, y0, z1), d = at(x0, y0, z1);
        Vector3f e = at(x0, y1, z0), f = at(x1, y1, z0), g = at(x1, y1, z1), h = at(x0, y1, z1);
        quad(p, glow, argb, e, f, g, h);
        quad(p, glow, shade(argb, .45F), a, b, c, d);
        quad(p, glow, shade(argb, .8F), a, b, f, e);
        quad(p, glow, shade(argb, .9F), d, c, g, h);
        quad(p, glow, shade(argb, .65F), a, d, h, e);
        quad(p, glow, shade(argb, .7F), b, c, g, f);
    }

    /** Two crossed ribbons between two points. */
    public static void beam(PoseStack p, boolean glow, int argb, Vector3f from, Vector3f to, float width) {
        Vector3f dir = new Vector3f(to).sub(from);
        if (dir.lengthSquared() < 1.0E-6F) return;
        Vector3f side = Math.abs(dir.y) > 0.9F * dir.length() ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        side.cross(dir).normalize().mul(width / 2);
        Vector3f other = new Vector3f(side).cross(dir).normalize().mul(width / 2);
        for (Vector3f s : new Vector3f[]{side, other})
            quad(p, glow, argb, new Vector3f(from).add(s), new Vector3f(to).add(s), new Vector3f(to).sub(s), new Vector3f(from).sub(s));
    }

    /** Textured additive plane given by its centre and two half-axes. */
    public static void sprite(PoseStack p, ResourceLocation tex, Vector3f c, Vector3f u, Vector3f w, float alpha) {
        Matrix4f m = new Matrix4f(p.last().pose());
        SPRITES.add(() -> {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, tex);
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int[][] k = {{-1, 1, 0, 0}, {-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}};
            for (int[] i : k)
                b.vertex(m, c.x + u.x * i[0] + w.x * i[1], c.y + u.y * i[0] + w.y * i[1], c.z + u.z * i[0] + w.z * i[1])
                        .uv(i[2], i[3]).color(1F, 1F, 1F, alpha).endVertex();
            Tesselator.getInstance().end();
        });
    }
}
