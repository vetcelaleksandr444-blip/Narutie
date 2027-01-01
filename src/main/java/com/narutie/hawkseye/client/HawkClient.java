package com.narutie.hawkseye.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.narutie.Eye;
import com.narutie.Narutie;
import com.narutie.Net;
import com.narutie.client.ClientState;
import com.narutie.hawkseye.HawkEye;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Клиентская часть Ястребиного глаза: кнопка Y, зум (H) и досье цели (C). */
public final class HawkClient {
    private HawkClient() {}

    private static final int KEY_C = 3, KEY_H = 5;

    static final KeyMapping TOGGLE = new KeyMapping("key.narutie.hawk", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, "key.categories.narutie");

    private static boolean zoomOn, infoOn = true;
    private static float zoom, previousZoom; // 0..1

    private static boolean active() {
        return ClientState.on && ClientState.eye == Eye.HAWK;
    }

    /** @return true, если кнопка обрабатывается только на клиенте */
    public static boolean handleLocal(int key) {
        if (!active() || (key != KEY_H && key != KEY_C)) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        if (key == KEY_H) {
            zoomOn = !zoomOn;
        } else {
            infoOn = !infoOn;
            mc.player.displayClientMessage(
                    Component.literal(infoOn ? "Досье цели включено" : "Досье цели выключено"), true);
        }
        return true;
    }

    @Mod.EventBusSubscriber(modid = Narutie.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE);
        }
    }

    @Mod.EventBusSubscriber(modid = Narutie.ID, value = Dist.CLIENT)
    public static final class Events {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (event.phase != TickEvent.Phase.END || mc.player == null || mc.isPaused()) return;
            while (TOGGLE.consumeClick()) Net.toServer(new Net.Select(-2));
            if (!active()) zoomOn = false;
            previousZoom = zoom;
            zoom += ((zoomOn ? 1F : 0F) - zoom) * 0.25F;
        }

        @SubscribeEvent
        public static void fov(ViewportEvent.ComputeFov event) {
            float current = previousZoom + (zoom - previousZoom) * (float) event.getPartialTick();
            if (current > 0.001F) event.setFOV(event.getFOV() * (1.0 - 0.75 * current));
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            zoomOn = false;
            zoom = previousZoom = 0;
        }
    }

    /** Строки на экране: скиллы с Shift и досье цели под прицелом. */
    public static void overlay(GuiGraphics g, Font font, int width, int height, int top) {
        shiftLine(g, font, "⇧U", "Уклонение + контратака", HawkEye.SHIFT_U, top + 103);
        shiftLine(g, font, "⇧I", "Взор x5, 80 блоков", HawkEye.SHIFT_I, top + 114);
        shiftLine(g, font, "⇧Z", "Самонаводящийся залп", HawkEye.SHIFT_Z, top + 125);
        shiftLine(g, font, "⇧V", "Сброс перезарядки", HawkEye.SHIFT_V, top + 136);
        if (infoOn) targetInfo(g, font, width, height);
    }

    private static void shiftLine(GuiGraphics g, Font font, String key, String name, int slot, int y) {
        int left = ClientState.cooldowns[slot];
        g.drawString(font, "[" + key + "] " + name + (left > 0 ? "  " + (left + 19) / 20 + "с" : ""), 4, y,
                left > 0 ? 0x808080 : 0xFFFFFF);
    }

    private static void targetInfo(GuiGraphics g, Font font, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Vec3 from = mc.player.getEyePosition();
        // луч обрывается на первом блоке
        Vec3 to = mc.player.pick(128, 1.0F, false).getLocation();
        LivingEntity target = null;
        double best = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity living) || !living.isAlive()) continue;
            var hit = e.getBoundingBox().inflate(0.3).clip(from, to);
            if (hit.isPresent() && from.distanceToSqr(hit.get()) < best) {
                best = from.distanceToSqr(hit.get());
                target = living;
            }
        }
        if (target == null) return;
        int x = width / 2 + 16, y = height / 2 - 20;
        g.fill(x - 4, y - 4, x + 110, y + 42, 0x90000000);
        g.drawString(font, target.getName(), x, y, Eye.HAWK.color);
        g.drawString(font, "HP: " + (int) Math.ceil(target.getHealth()) + " / " + (int) target.getMaxHealth(),
                x, y + 11, 0xFF6060);
        g.drawString(font, "Броня: " + target.getArmorValue(), x, y + 21, 0xC0C0C0);
        g.drawString(font, "Дистанция: " + String.format("%.1f", Math.sqrt(best)) + " м", x, y + 31, 0xFFFFFF);
    }
}
