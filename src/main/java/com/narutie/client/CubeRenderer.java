package com.narutie.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.narutie.CubeEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Матовый чёрный куб с красной окантовкой. */
public class CubeRenderer extends EntityRenderer<CubeEntity> {
    private final EntityRendererProvider.Context context;

    public CubeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.context = context;
    }

    @Override
    public void render(CubeEntity cube, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float size = cube.size();
        pose.pushPose();
        pose.translate(-size / 2, 0, -size / 2);
        pose.scale(size, size, size);
        context.getBlockRenderDispatcher().renderSingleBlock(Blocks.BLACK_CONCRETE.defaultBlockState(),
                pose, buffers, light, OverlayTexture.NO_OVERLAY);
        LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()),
                new AABB(-0.004, -0.004, -0.004, 1.004, 1.004, 1.004), 1.0F, 0.05F, 0.1F, 1.0F);
        pose.popPose();
        super.render(cube, yaw, partial, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(CubeEntity cube) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
