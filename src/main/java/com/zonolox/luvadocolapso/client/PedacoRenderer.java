package com.zonolox.luvadocolapso.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.zonolox.luvadocolapso.PedacoEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

public class PedacoRenderer extends EntityRenderer<PedacoEntity> {
    public PedacoRenderer(EntityRendererProvider.Context c) {
        super(c);
        this.shadowRadius = 0.6f;
    }

    @Override
    public void render(PedacoEntity e, float yaw, float parcial, PoseStack pose, MultiBufferSource buf, int luz) {
        float t = e.tickCount + parcial;
        BlockRenderDispatcher d = Minecraft.getInstance().getBlockRenderer();
        pose.pushPose();
        pose.translate(0, 0.5, 0);
        float v = e.partes().size() > 1 ? 1.6f : 5f; // pedaco grande gira devagar
        pose.mulPose(Vector3f.YP.rotationDegrees(t * v));
        pose.mulPose(Vector3f.XP.rotationDegrees((float) Math.sin(t * 0.08f) * 14f));
        for (PedacoEntity.Parte p : e.partes()) {
            pose.pushPose();
            pose.translate(p.pos().getX() - 0.5, p.pos().getY() - 0.5, p.pos().getZ() - 0.5);
            d.renderSingleBlock(p.estado(), pose, buf, luz, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
        super.render(e, yaw, parcial, pose, buf, luz);
    }

    @Override
    public ResourceLocation getTextureLocation(PedacoEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
