package com.narutie.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.narutie.Eye;
import com.narutie.Narutie;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** Анимация активации и список скиллов на экране. */
public final class Overlay {
    private Overlay() {}

    static ResourceLocation texture(Eye eye) {
        return new ResourceLocation(Narutie.ID, "textures/gui/" + eye.id + ".png");
    }

    static void drawEye(GuiGraphics g, Eye eye, int cx, int cy, int size, float angle) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        g.blit(texture(eye), -size / 2, -size / 2, size, size, 0, 0, 256, 256, 256, 256);
        g.pose().popPose();
    }

    public static void render(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        if (ClientState.on && !mc.options.renderDebug) skills(g, mc.font, height);
        if (ClientState.animation > 0) activation(g, mc.font, partial, width, height);
    }

    private static void activation(GuiGraphics g, Font font, float partial, int width, int height) {
        Eye eye = ClientState.animationEye;
        float t = ClientState.ANIMATION_TICKS - ClientState.animation + partial;
        float progress = Math.min(1F, t / ClientState.ANIMATION_TICKS);
        float fade = progress > 0.7F ? (1F - progress) / 0.3F : 1F;

        // вспышка цвета глаза
        int flash = (int) (190 * Math.max(0F, 1F - t / 14F) + 50 * fade);
        g.fill(0, 0, width, height, (Math.min(255, flash) << 24) | eye.color);

        // прокрутка: быстро вращается и тормозит
        float ease = 1F - (1F - progress) * (1F - progress) * (1F - progress);
        int size = (int) (Math.min(width, height) * 0.55F * Math.min(1F, 0.3F + t / 10F));
        RenderSystem.enableBlend();
        g.setColor(1F, 1F, 1F, Math.max(0F, fade));
        drawEye(g, eye, width / 2, height / 2, size, ease * 1440F);
        g.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
        if (fade > 0.3F) {
            g.drawCenteredString(font, eye.title.toUpperCase(), width / 2, height / 2 + size / 2 + 8, eye.color);
        }
    }

    private static void skills(GuiGraphics g, Font font, int height) {
        Eye eye = ClientState.eye;
        int y = height / 2 - 70;
        drawEye(g, eye, 14, y - 10, 20, 0);
        g.drawString(font, eye.title, 28, y - 14, eye.color);
        for (int i = 0; i < Eye.SKILLS; i++) {
            line(g, font, ClientSetup.SKILL_KEYS[i].getTranslatedKeyMessage().getString(),
                    eye.skills[i], ClientState.cooldowns[i], y + 4 + i * 11);
        }
        if (eye == Eye.TENSEIGAN) {
            line(g, font, "⇧X", "Падение Луны", ClientState.cooldowns[Eye.SLOT_MOONFALL], y + 108);
            line(g, font, "⇧V", "Восстановление", ClientState.cooldowns[Eye.SLOT_RESTORE], y + 119);
            line(g, font, "⇧I", "Марионетки", ClientState.cooldowns[Eye.SLOT_PUPPETS], y + 130);
        }
    }

    private static void line(GuiGraphics g, Font font, String key, String name, int cooldown, int y) {
        String text = "[" + key + "] " + name + (cooldown > 0 ? "  " + (cooldown + 19) / 20 + "с" : "");
        g.drawString(font, text, 4, y, cooldown > 0 ? 0x808080 : 0xFFFFFF);
    }
}
