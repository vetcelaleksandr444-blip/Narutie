package com.narutie;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class Skills {
    private Skills() {}

    public static void use(ServerPlayer p, int key, boolean shift) {
        if (key < 0 || key >= Eye.SKILLS) return;
        if (!PlayerEyes.isOn(p)) {
            p.displayClientMessage(Component.literal("Сначала активируй глаз (G)"), true);
            return;
        }
        Eye eye = PlayerEyes.current(p);
        if (!PlayerEyes.has(p, eye)) return;

        int slot = key;
        if (eye == Eye.TENSEIGAN && shift) {
            // порядок кнопок: R=0 Z=1 X=2 C=3 V=4 H=5 J=6 U=7 I=8
            if (key == 2) slot = Eye.SLOT_MOONFALL;       // Shift+X
            else if (key == 4) slot = Eye.SLOT_RESTORE;   // Shift+V
            else if (key == 8) slot = Eye.SLOT_PUPPETS;   // Shift+I
        }

        PlayerEyes.State state = PlayerEyes.state(p);
        int index = eye.ordinal() * Eye.SLOTS + slot;
        long now = p.server.getTickCount();
        if (state.readyAt[index] > now) return;

        boolean used = eye == Eye.TENSEIGAN ? Tenseigan.use(p, slot) : Ketsuryugan.use(p, slot);
        if (used) {
            state.readyAt[index] = now + eye.cooldownTicks(slot);
            PlayerEyes.sync(p);
        }
    }
}
