package com.narutie;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Что пробуждено, что активно, кулдауны и режимы игрока. */
public final class PlayerEyes {
    private PlayerEyes() {}

    public static class State {
        public boolean chakraMode;
        public boolean bloodMode;
        public boolean orbs;
        public boolean destField;
        public final long[] readyAt = new long[Eye.SLOTS * Eye.values().length];
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    public static State state(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> new State());
    }

    public static void forget(ServerPlayer player) {
        STATES.remove(player.getUUID());
    }

    public static void clearAll() {
        STATES.clear();
    }

    // PlayerPersisted переживает смерть игрока
    static CompoundTag data(ServerPlayer player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static int mask(ServerPlayer p) {
        return data(p).getInt("narutieEyes");
    }

    public static boolean has(ServerPlayer p, Eye eye) {
        return (mask(p) & eye.bit()) != 0;
    }

    public static Eye current(ServerPlayer p) {
        return Eye.byOrdinal(data(p).getInt("narutieCurrent"));
    }

    public static boolean isOn(ServerPlayer p) {
        return data(p).getBoolean("narutieOn");
    }

    public static void awaken(ServerPlayer p, Eye eye) {
        data(p).putInt("narutieEyes", mask(p) | eye.bit());
        Util.sound(p, "awaken", 1.2F, 1.0F);
        p.displayClientMessage(Component.literal("Пробуждён " + eye.title + "!"), false);
        activate(p, eye);
    }

    /** Включить выбранный глаз: анимация, вспышка, звук. */
    public static void activate(ServerPlayer p, Eye eye) {
        if (!has(p, eye)) return;
        endModes(p);
        data(p).putInt("narutieCurrent", eye.ordinal());
        data(p).putBoolean("narutieOn", true);
        Util.sound(p, switch (eye) {
            case TENSEIGAN -> "tensei_activate";
            case KETSURYUGAN -> "ketsu_activate";
            case KOKUGAN -> "koku_activate";
            case DESTRUCTION -> "dest_activate";
            case HAWK -> "hawk_activate";
        }, 1.0F, 1.0F);
        Util.particles(p.serverLevel(), new DustParticleOptions(Util.rgb(eye.color), 1.5F),
                p.position().add(0, 1.5, 0), 60, 0.6, 0.6, 0.6, 0.1);
        Net.sendActivate(p, eye);
        sync(p);
    }

    public static void toggle(ServerPlayer p) {
        if (mask(p) == 0) {
            p.displayClientMessage(Component.literal("Глаза ещё не пробуждены"), true);
            return;
        }
        if (isOn(p)) {
            endModes(p);
            data(p).putBoolean("narutieOn", false);
            p.displayClientMessage(Component.literal(current(p).title + " деактивирован"), true);
            sync(p);
        } else {
            Eye eye = current(p);
            if (!has(p, eye)) {
                for (Eye other : Eye.values()) {
                    if (has(p, other)) { eye = other; break; }
                }
            }
            activate(p, eye);
        }
    }

    public static void reset(ServerPlayer p) {
        endModes(p);
        data(p).remove("narutieEyes");
        data(p).remove("narutieOn");
        data(p).remove("narutieCurrent");
        data(p).remove("narutieStage");
        data(p).remove("narutieMaxStage");
        data(p).remove("narutieKills");
        data(p).remove("narutiePocket");
        data(p).remove("narutieForm");
        data(p).remove("narutieMaxForm");
        data(p).remove("narutieDestKills");
        data(p).remove("narutieVillagers");
        sync(p);
    }

    public static void endModes(ServerPlayer p) {
        State s = state(p);
        s.chakraMode = false;
        s.bloodMode = false;
        s.orbs = false;
        s.destField = false;
        Micro.set(p, false);
        setFlight(p, false);
    }

    /** Полёт в режиме чакры. Флаг хранится, чтобы снять полёт даже после перезахода. */
    public static void setFlight(ServerPlayer p, boolean on) {
        boolean survival = !p.isCreative() && !p.isSpectator();
        if (on) {
            if (survival && !p.getAbilities().mayfly) {
                data(p).putBoolean("narutieFlight", true);
                p.getAbilities().mayfly = true;
                p.onUpdateAbilities();
            }
        } else if (data(p).getBoolean("narutieFlight")) {
            data(p).remove("narutieFlight");
            if (survival) {
                p.getAbilities().mayfly = false;
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                p.fallDistance = 0;
            }
        }
    }

    public static void sync(ServerPlayer p) {
        State s = state(p);
        long now = p.server.getTickCount();
        int[] left = new int[Eye.SLOTS];
        Eye eye = current(p);
        for (int i = 0; i < Eye.SLOTS; i++) left[i] = (int) Math.max(0, s.readyAt[eye.ordinal() * Eye.SLOTS + i] - now);
        Net.sendSync(p, mask(p), eye.ordinal(), isOn(p), left,
                eye == Eye.DESTRUCTION ? Destruction.form(p) : Kokugan.stage(p),
                eye == Eye.DESTRUCTION ? Destruction.maxForm(p) : Kokugan.maxStage(p), Kokugan.pocketSize(p),
                MoonAwakening.kills(p));
    }
}
