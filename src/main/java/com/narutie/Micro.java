package com.narutie;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Микро-форма: кто уменьшен и какой у него хитбокс (нужно и на сервере, и на клиенте). */
@Mod.EventBusSubscriber(modid = Narutie.ID)
public final class Micro {
    private Micro() {}

    private static final Set<UUID> SERVER = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> CLIENT = ConcurrentHashMap.newKeySet();

    public static boolean is(Player p) {
        return (p.level().isClientSide ? CLIENT : SERVER).contains(p.getUUID());
    }

    public static void set(ServerPlayer p, boolean on) {
        boolean changed = on ? SERVER.add(p.getUUID()) : SERVER.remove(p.getUUID());
        if (changed) {
            p.refreshDimensions();
            Net.sendMicro(p.getUUID(), on);
        }
    }

    public static void setClient(UUID id, boolean on) {
        if (on) CLIENT.add(id);
        else CLIENT.remove(id);
    }

    public static void sendAllTo(ServerPlayer viewer) {
        for (UUID id : SERVER) Net.sendMicroTo(viewer, id);
    }

    public static void clearServer() {
        SERVER.clear();
    }

    public static void clearClient() {
        CLIENT.clear();
    }

    @SubscribeEvent
    public static void size(EntityEvent.Size event) {
        // во время конструктора сущности UUID и мир игрока ещё могут быть не готовы
        if (event.getEntity() instanceof Player p && p.getGameProfile() != null && is(p)) {
            event.setNewSize(EntityDimensions.scalable(0.1F, 0.2F));
            event.setNewEyeHeight(0.15F);
        }
    }
}
