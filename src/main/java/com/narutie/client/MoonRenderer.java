package com.narutie.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.narutie.MoonEntity;
import com.narutie.Narutie;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Шар с текстурой луны. */
public class MoonRenderer extends EntityRenderer<MoonEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(Narutie.ID, "textures/entity/moon.png");
    private static final int SEGMENTS = 32, RINGS = 18;

    public MoonRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(MoonEntity moon, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float radius = MoonEntity.SIZE / 2;
        pose.pushPose();
        pose.translate(0, radius, 0);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        for (int ring = 0; ring < RINGS; ring++) {
            for (int s = 0; s < SEGMENTS; s++) {
                point(buffer, matrix, normal, radius, s, ring);
                point(buffer, matrix, normal, radius, s, ring + 1);
                point(buffer, matrix, normal, radius, s + 1, ring + 1);
                point(buffer, matrix, normal, radius, s + 1, ring);
            }
        }
        pose.popPose();
        super.render(moon, yaw, partial, pose, buffers, light);
    }

    private static void point(VertexConsumer buffer, Matrix4f matrix, Matrix3f normal, float radius, int s, int ring) {
        double theta = Math.PI * 2 * s / SEGMENTS;
        double phi = Math.PI * ring / RINGS;
        float x = (float) (Math.sin(phi) * Math.cos(theta));
        float y = (float) Math.cos(phi);
        float z = (float) (Math.sin(phi) * Math.sin(theta));
        buffer.vertex(matrix, x * radius, y * radius, z * radius)
                .color(255, 255, 255, 255)
                .uv((float) s / SEGMENTS, (float) ring / RINGS)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(normal, x, y, z)
                .endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(MoonEntity moon) {
        return TEXTURE;
    }
}
