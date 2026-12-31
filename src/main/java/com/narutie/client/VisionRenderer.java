package com.narutie.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.narutie.Eye;
import com.narutie.Narutie;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Взор жизненной силы: пламя над целями сквозь стены и траектории снарядов. */
@Mod.EventBusSubscriber(modid = Narutie.ID, value = Dist.CLIENT)
public final class VisionRenderer {
    private VisionRenderer() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mc.level == null || mc.player == null
                || !ClientState.on || ClientState.eye != Eye.KOKUGAN) return;

        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        PoseStack pose = event.getPoseStack();
        float partial = event.getPartialTick();
        double radius = 24 + ClientState.stage * 6;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || entity.distanceTo(mc.player) > radius) continue;
            if (entity instanceof LivingEntity living && !(living instanceof ArmorStand) && living.isAlive()) {
                // чем больше сил, тем крупнее и ярче пламя
                float health = Math.min(1F, living.getHealth() / living.getMaxHealth());
                float power = Math.min(2F, Math.max(0.7F, living.getMaxHealth() / 20F));
                float flicker = 1F + 0.12F * (float) Math.sin((living.tickCount + partial) * 0.6F);
                float h = (0.15F + 0.65F * health) * power * flicker;
                Vec3 at = living.getPosition(partial).add(0, living.getBbHeight() + 0.25, 0).subtract(cam);
                pose.pushPose();
                pose.translate(at.x, at.y, at.z);
                pose.mulPose(camera.rotation());
                Matrix4f matrix = pose.last().pose();
                buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
                flame(buffer, matrix, h * 0.35F, h, 1F, 0.25F + 0.45F * health, 0.05F, 0.25F + 0.45F * health);
                flame(buffer, matrix, h * 0.17F, h * 0.6F, 1F, 0.95F, 0.4F, 0.3F + 0.5F * health);
                Tesselator.getInstance().end();
                pose.popPose();
            } else if (entity instanceof Projectile && entity.getDeltaMovement().lengthSqr() > 0.05) {
                Vec3 at = entity.getPosition(partial).subtract(cam);
                Vec3 end = at.add(entity.getDeltaMovement().scale(8));
                Matrix4f matrix = pose.last().pose();
                buffer.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
                vertex(buffer, matrix, (float) at.x, (float) at.y, (float) at.z, 1F, 0.1F, 0.1F, 1F);
                vertex(buffer, matrix, (float) end.x, (float) end.y, (float) end.z, 1F, 0.8F, 0.1F, 0.2F);
                Tesselator.getInstance().end();
            }
        }

        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void flame(BufferBuilder buffer, Matrix4f m, float w, float h, float r, float g, float b, float a) {
        vertex(buffer, m, -w, h * 0.3F, 0, r, g, b, a);
        vertex(buffer, m, 0, 0, 0, r, g, b, a);
        vertex(buffer, m, w, h * 0.3F, 0, r, g, b, a);
        vertex(buffer, m, -w, h * 0.3F, 0, r, g, b, a);
        vertex(buffer, m, w, h * 0.3F, 0, r, g, b, a);
        vertex(buffer, m, 0, h, 0, r, g, b, a);
    }

    private static void vertex(BufferBuilder buffer, Matrix4f m, float x, float y, float z,
                               float r, float g, float b, float a) {
        buffer.vertex(m, x, y, z).color(r, g, b, a).endVertex();
    }
}
