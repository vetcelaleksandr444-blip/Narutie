package com.narutie;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 50 убитых жителей с активным Тенсейганом пробуждают Луну. */
@Mod.EventBusSubscriber(modid = Narutie.ID)
public final class MoonAwakening {
    private MoonAwakening() {}

    public static final int NEEDED = 50;

    public static int kills(ServerPlayer p) {
        return PlayerEyes.data(p).getInt("narutieVillagers");
    }

    public static boolean awakened(ServerPlayer p) {
        return kills(p) >= NEEDED;
    }

    public static void set(ServerPlayer p, int count) {
        boolean before = awakened(p);
        PlayerEyes.data(p).putInt("narutieVillagers", count);
        if (!before && awakened(p)) {
            Util.sound(p, "awaken", 2.0F, 0.7F);
            p.sendSystemMessage(Component.literal("Падение Луны пробудилось! (Shift+X)"));
            if (PlayerEyes.has(p, Eye.TENSEIGAN)) Net.sendActivate(p, Eye.TENSEIGAN);
        } else if (!before) {
            p.displayClientMessage(Component.literal("Жители: " + count + "/" + NEEDED), true);
        }
        PlayerEyes.sync(p);
    }

    @SubscribeEvent
    public static void kill(LivingDeathEvent event) {
        if (event.getEntity() instanceof Villager && event.getSource().getEntity() instanceof ServerPlayer p
                && PlayerEyes.isOn(p) && PlayerEyes.current(p) == Eye.TENSEIGAN && !awakened(p)) {
            set(p, kills(p) + 1);
        }
    }
}
