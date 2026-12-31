package com.narutie.client;

import com.narutie.Eye;
import com.narutie.Micro;
import com.narutie.Net;

/** То, что клиент знает о глазах. Не ссылается на клиентские классы, чтобы безопасно грузиться из Net. */
public final class ClientState {
    private ClientState() {}

    public static int mask;
    public static Eye eye = Eye.TENSEIGAN;
    public static boolean on;
    public static final int[] cooldowns = new int[Eye.SLOTS];
    public static final int ANIMATION_TICKS = 40;
    public static int animation;
    public static Eye animationEye = Eye.TENSEIGAN;

    public static int stage = 1, maxStage = 1, pocket, villagers;
    public static int zoom;

    public static void micro(Net.Micro m) {
        ClientEvents.micro(m.player(), m.on());
    }

    public static void zoom() {
        zoom = 8;
    }

    public static void sync(Net.Sync m) {
        stage = m.stage();
        maxStage = m.maxStage();
        pocket = m.pocket();
        villagers = m.villagers();
        mask = m.mask();
        eye = Eye.byOrdinal(m.eye());
        on = m.on();
        for (int i = 0; i < cooldowns.length; i++) {
            cooldowns[i] = i < m.cooldowns().length ? m.cooldowns()[i] : 0;
        }
    }

    public static void activate(int ordinal) {
        animationEye = Eye.byOrdinal(ordinal);
        animation = ANIMATION_TICKS;
    }

    public static void tick() {
        if (animation > 0) animation--;
        if (zoom > 0) zoom--;
        for (int i = 0; i < cooldowns.length; i++) {
            if (cooldowns[i] > 0) cooldowns[i]--;
        }
    }
}
