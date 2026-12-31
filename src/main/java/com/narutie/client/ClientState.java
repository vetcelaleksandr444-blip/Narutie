package com.narutie.client;

import com.narutie.Eye;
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

    public static void sync(Net.Sync m) {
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
        for (int i = 0; i < cooldowns.length; i++) {
            if (cooldowns[i] > 0) cooldowns[i]--;
        }
    }
}
