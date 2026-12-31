package com.narutie.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.narutie.Eye;
import com.narutie.Narutie;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Narutie.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    public static final String[] KEY_NAMES = {"R", "Z", "X", "C", "V", "H", "J", "U", "I"};
    private static final int[] KEY_CODES = {
            GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V,
            GLFW.GLFW_KEY_H, GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_U, GLFW.GLFW_KEY_I};

    static final KeyMapping[] SKILL_KEYS = new KeyMapping[Eye.SKILLS];
    static final KeyMapping EYE_KEY = key("key.narutie.eye", GLFW.GLFW_KEY_G);

    static {
        for (int i = 0; i < SKILL_KEYS.length; i++) {
            SKILL_KEYS[i] = key("key.narutie.skill" + (i + 1), KEY_CODES[i]);
        }
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping(name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, "key.categories.narutie");
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : SKILL_KEYS) event.register(key);
        event.register(EYE_KEY);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Narutie.CUBE.get(), CubeRenderer::new);
        event.registerEntityRenderer(Narutie.MOON.get(), MoonRenderer::new);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("eyes", Overlay::render);
    }
}
