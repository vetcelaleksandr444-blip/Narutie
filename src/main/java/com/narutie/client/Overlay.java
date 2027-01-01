package com.narutie.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.narutie.Eye;
import com.narutie.MoonAwakening;
import com.narutie.Narutie;
import com.narutie.hawkseye.client.HawkClient;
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

    /** У Кокугана своя картинка на каждую стадию колеса. */
    static ResourceLocation texture(Eye eye, int stage) {
        if (eye == Eye.DESTRUCTION) {
            int form = ClientState.eye == Eye.DESTRUCTION ? Math.max(1, Math.min(4, stage)) : 1;
            return new ResourceLocation(Narutie.ID, "textures/gui/destruction_" + form + ".png");
        }
        if (eye != Eye.KOKUGAN) return texture(eye);
        // стадия принадлежит Кокугану, только пока он выбран (у Глаз разрушения там номер формы)
        int shown = ClientState.eye == Eye.KOKUGAN ? Math.max(1, Math.min(8, stage)) : 8;
        return new ResourceLocation(Narutie.ID, "textures/gui/kokugan_" + shown + ".png");
    }

    static void drawEye(GuiGraphics g, Eye eye, int cx, int cy, int size, float angle) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        g.blit(texture(eye, ClientState.stage), -size / 2, -size / 2, size, size, 0, 0, 256, 256, 256, 256);
        g.pose().popPose();
    }

    public static void render(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        if (ClientState.on && !mc.options.renderDebug) {
            skills(g, mc.font, height);
            if (ClientState.eye == Eye.HAWK) HawkClient.overlay(g, mc.font, width, height, height / 2 - 70);
        }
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
        float angle = ease * 1440F;
        if (eye == Eye.KOKUGAN) {
            // затемнение краёв и колесо, щёлкающее по одной спице
            vignette(g, width, height, fade);
            float step = t / 4F;
            float snap = Math.min(1F, (step - (int) step) * 3F);
            angle = Math.min(8F, (int) step + snap) * 45F;
        }
        drawEye(g, eye, width / 2, height / 2, size, angle);
        g.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
        if (fade > 0.3F) {
            g.drawCenteredString(font, eye.title.toUpperCase(), width / 2, height / 2 + size / 2 + 8, eye.color);
        }
    }

    private static void vignette(GuiGraphics g, int width, int height, float fade) {
        int band = Math.min(width, height) / 3;
        for (int i = 0; i < 16; i++) {
            int a = (int) (26 * fade * (16 - i) / 16F) << 24;
            int from = band * i / 16, to = band * (i + 1) / 16;
            for (int layer = 0; layer < 4; layer++) {
                g.fill(0, from, width, to, a);
                g.fill(0, height - to, width, height - from, a);
                g.fill(from, 0, to, height, a);
                g.fill(width - to, 0, width - from, height, a);
            }
        }
    }

    private static void skills(GuiGraphics g, Font font, int height) {
        Eye eye = ClientState.eye;
        int y = height / 2 - 70;
        drawEye(g, eye, 14, y - 10, 20, 0);
        g.drawString(font, eye.title, 28, y - 14, eye.color);
        if (eye == Eye.KOKUGAN) {
            g.drawString(font, "Стадия " + ClientState.stage + "/" + ClientState.maxStage
                    + "  Карман: " + ClientState.pocket, 4, y + 70, eye.color);
        }
        if (eye == Eye.DESTRUCTION) {
            g.drawString(font, "Форма " + ClientState.stage + "/" + ClientState.maxStage, 4, y + 103, eye.color);
        }
        for (int i = 0; i < Eye.SKILLS; i++) {
            if (eye.skills[i].isEmpty()) continue;
            line(g, font, ClientSetup.SKILL_KEYS[i].getTranslatedKeyMessage().getString(),
                    eye.skills[i], ClientState.cooldowns[i], y + 4 + i * 11);
        }
        if (eye == Eye.KETSURYUGAN) {
            line(g, font, "⇧X", "Буря драконов", ClientState.cooldowns[Eye.SLOT_MOONFALL], y + 108);
        }
        if (eye == Eye.TENSEIGAN) {
            line(g, font, "⇧X", ClientState.villagers >= MoonAwakening.NEEDED ? "Пробуждённая Луна" : "Падение Луны", ClientState.cooldowns[Eye.SLOT_MOONFALL], y + 108);
            line(g, font, "⇧V", "Восстановление", ClientState.cooldowns[Eye.SLOT_RESTORE], y + 119);
            line(g, font, "⇧I", "Марионетки", ClientState.cooldowns[Eye.SLOT_PUPPETS], y + 130);
            if (ClientState.villagers < MoonAwakening.NEEDED) {
                g.drawString(font, "Жители: " + ClientState.villagers + "/" + MoonAwakening.NEEDED, 4, y + 143, eye.color);
            }
        }
    }

    private static void line(GuiGraphics g, Font font, String key, String name, int cooldown, int y) {
        String text = "[" + key + "] " + name + (cooldown > 0 ? "  " + (cooldown + 19) / 20 + "с" : "");
        g.drawString(font, text, 4, y, cooldown > 0 ? 0x808080 : 0xFFFFFF);
    }
}
