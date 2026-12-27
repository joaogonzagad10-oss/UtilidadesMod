package com.zonolox.luvadocolapso.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import com.zonolox.luvadocolapso.BuracoNegroEntity;
import com.zonolox.luvadocolapso.LuvaMod;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Esfera preta com disco de luz girando em volta. */
public class BuracoNegroRenderer extends EntityRenderer<BuracoNegroEntity> {
    private static final ResourceLocation DISCO = new ResourceLocation(LuvaMod.ID, "textures/entity/disco.png");
    private static final ResourceLocation NUCLEO = new ResourceLocation(LuvaMod.ID, "textures/entity/nucleo_negro.png");

    public BuracoNegroRenderer(EntityRendererProvider.Context c) { super(c); }

    @Override
    public void render(BuracoNegroEntity e, float yaw, float parcial, PoseStack pose, MultiBufferSource buf, int luz) {
        float t = e.tickCount + parcial;
        float s = Mth.clamp(t / 12f, 0, 1) * (1f + 0.05f * Mth.sin(t * 0.5f));
        if (t > BuracoNegroEntity.DURACAO - 8) s *= Math.max(0.1f, (BuracoNegroEntity.DURACAO - t) / 8f); // encolhe antes de explodir
        pose.pushPose();
        pose.translate(0, 0.75, 0);
        pose.scale(s, s, s);

        // esfera
        VertexConsumer v = buf.getBuffer(RenderType.entityCutoutNoCull(NUCLEO));
        int lados = 14, aneis = 8;
        for (int i = 0; i < aneis; i++) for (int j = 0; j < lados; j++) {
            esfera(v, pose, i, j, aneis, lados);
            esfera(v, pose, i, j + 1, aneis, lados);
            esfera(v, pose, i + 1, j + 1, aneis, lados);
            esfera(v, pose, i + 1, j, aneis, lados);
        }

        // disco inclinado (luz somada)
        VertexConsumer d = buf.getBuffer(RenderType.eyes(DISCO));
        for (int k = 0; k < 3; k++) {
            pose.pushPose();
            pose.mulPose(Vector3f.ZP.rotationDegrees(18));
            pose.mulPose(Vector3f.YP.rotationDegrees(t * (9 - k * 2.5f) + k * 50));
            plano(d, pose, 2.6f - k * 0.45f, k * 0.03f, k == 1 ? 0xFFB070FF : 0xFFFF9A50);
            pose.popPose();
        }
        // halo sempre virado pra camera
        pose.pushPose();
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Vector3f.XP.rotationDegrees(90));
        pose.mulPose(Vector3f.YP.rotationDegrees(-t * 6));
        plano(d, pose, 1.45f, 0, 0xFFC080FF);
        pose.popPose();

        pose.popPose();
        super.render(e, yaw, parcial, pose, buf, luz);
    }

    private static void esfera(VertexConsumer v, PoseStack p, int i, int j, int aneis, int lados) {
        double a = Math.PI * i / aneis, b = Math.PI * 2 * j / lados;
        float x = (float) (Math.sin(a) * Math.cos(b)), y = (float) Math.cos(a), z = (float) (Math.sin(a) * Math.sin(b));
        v.vertex(p.last().pose(), x * 0.75f, y * 0.75f, z * 0.75f).color(255, 255, 255, 255).uv(j / (float) lados, i / (float) aneis)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(p.last().normal(), x, y, z).endVertex();
    }

    /** Quadrado deitado, desenhado dos dois lados. */
    private static void plano(VertexConsumer v, PoseStack p, float r, float y, int cor) {
        float[][] c = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};
        for (int lado = 0; lado < 2; lado++) for (int k = 0; k < 4; k++) {
            float[] q = c[lado == 0 ? k : 3 - k];
            v.vertex(p.last().pose(), q[0] * r, y, q[1] * r).color(cor >> 16 & 255, cor >> 8 & 255, cor & 255, 255)
                    .uv((q[0] + 1) / 2, (q[1] + 1) / 2).overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(LightTexture.FULL_BRIGHT).normal(p.last().normal(), 0, 1, 0).endVertex();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(BuracoNegroEntity e) { return DISCO; }
}
