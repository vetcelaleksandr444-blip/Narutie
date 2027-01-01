package com.narutie.client;

import com.narutie.Eye;
import com.narutie.Micro;
import com.narutie.Narutie;
import com.narutie.Net;
import com.narutie.hawkseye.client.HawkClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Narutie.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.player == null || mc.isPaused()) return;
        ClientState.tick();

        while (ClientSetup.EYE_KEY.consumeClick()) {
            if (!Screen.hasShiftDown()) {
                Net.toServer(new Net.Select(-1));
            } else if (Integer.bitCount(ClientState.mask) >= 2) {
                mc.setScreen(new EyeMenuScreen());
            } else {
                mc.player.displayClientMessage(Component.literal("Меню откроется, когда пробуждены хотя бы два глаза"), true);
            }
        }
        for (int i = 0; i < Eye.SKILLS; i++) {
            while (ClientSetup.SKILL_KEYS[i].consumeClick()) {
                if (!HawkClient.handleLocal(i)) Net.toServer(new Net.Skill(i, Screen.hasShiftDown()));
            }
        }
    }

    static void micro(java.util.UUID id, boolean on) {
        Micro.setClient(id, on);
        var level = Minecraft.getInstance().level;
        if (level != null) {
            var player = level.getPlayerByUUID(id);
            if (player != null) player.refreshDimensions();
        }
    }

    /** Лёгкий зум, когда взгляд фокусируется на цели. */
    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov event) {
        if (ClientState.zoom > 0) event.setFOV(event.getFOV() * (1.0 - 0.03 * ClientState.zoom));
    }

    @SubscribeEvent
    public static void renderMicroPre(RenderPlayerEvent.Pre event) {
        if (!Micro.is(event.getEntity())) return;
        event.getPoseStack().pushPose();
        event.getPoseStack().scale(0.1F, 0.1F, 0.1F);
    }

    @SubscribeEvent
    public static void renderMicroPost(RenderPlayerEvent.Post event) {
        if (Micro.is(event.getEntity())) event.getPoseStack().popPose();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.mask = 0;
        ClientState.on = false;
        ClientState.animation = 0;
        ClientState.zoom = 0;
        Micro.clearClient();
    }
}
