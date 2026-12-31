package com.narutie.client;

import com.narutie.Eye;
import com.narutie.Narutie;
import com.narutie.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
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
            } else if (ClientState.mask == 3) {
                mc.setScreen(new EyeMenuScreen());
            } else {
                mc.player.displayClientMessage(Component.literal("Меню откроется, когда пробуждены оба глаза"), true);
            }
        }
        for (int i = 0; i < Eye.SKILLS; i++) {
            while (ClientSetup.SKILL_KEYS[i].consumeClick()) {
                Net.toServer(new Net.Skill(i, Screen.hasShiftDown()));
            }
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.mask = 0;
        ClientState.on = false;
        ClientState.animation = 0;
    }
}
