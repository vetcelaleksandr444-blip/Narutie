package com.narutie;

import com.narutie.hawkseye.HawkEye;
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
        if (!PlayerEyes.has(p, eye) || eye.skills[key].isEmpty()) return;

        int slot = key;
        if (eye == Eye.TENSEIGAN && shift) {
            // порядок кнопок: R=0 Z=1 X=2 C=3 V=4 H=5 J=6 U=7 I=8
            if (key == 2) slot = Eye.SLOT_MOONFALL;       // Shift+X
            else if (key == 4) slot = Eye.SLOT_RESTORE;   // Shift+V
            else if (key == 8) slot = Eye.SLOT_PUPPETS;   // Shift+I
        } else if (eye == Eye.KETSURYUGAN && shift && key == 2) {
            slot = Eye.SLOT_MOONFALL;                     // Shift+X: буря драконов
        }

        if (eye == Eye.HAWK) slot = HawkEye.shiftSlot(key, shift);

        PlayerEyes.State state = PlayerEyes.state(p);
        int index = eye.ordinal() * Eye.SLOTS + slot;
        long now = p.server.getTickCount();
        if (state.readyAt[index] > now) return;

        boolean used = switch (eye) {
            case TENSEIGAN -> Tenseigan.use(p, slot);
            case KETSURYUGAN -> Ketsuryugan.use(p, slot);
            case KOKUGAN -> Kokugan.use(p, slot);
            case DESTRUCTION -> Destruction.use(p, slot);
            case HAWK -> HawkEye.use(p, slot);
        };
        if (used) {
            int cooldown = eye.cooldownTicks(slot);
            // каждая стадия колеса ускоряет способности на 6%
            if (eye == Eye.KOKUGAN) cooldown = Math.round(cooldown * (1F - 0.06F * (Kokugan.stage(p) - 1)));
            state.readyAt[index] = now + cooldown;
            PlayerEyes.sync(p);
        }
    }
}
