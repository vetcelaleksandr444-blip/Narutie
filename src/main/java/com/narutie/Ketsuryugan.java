package com.narutie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class Ketsuryugan {
    private Ketsuryugan() {}

    private static final int BLOOD = 0xB00018, DARK = 0x60000C;

    public static boolean use(ServerPlayer p, int slot) {
        switch (slot) {
            case 0 -> bullet(p);
            case 1 -> { return genjutsu(p); }
            case 2 -> dragon(p);
            case 3 -> bloodMode(p);
            case 4 -> { return boil(p); }
            case 5 -> spikes(p);
            case 6 -> lake(p);
            case 7 -> { return control(p); }
            case 8 -> bloodSense(p);
            case Eye.SLOT_MOONFALL -> dragonStorm(p);
            default -> { return false; }
        }
        return true;
    }

    private static LivingEntity target(ServerPlayer p, double range) {
        LivingEntity t = Util.lookTarget(p, range);
        if (t == null) p.displayClientMessage(Component.literal("Нет цели"), true);
        return t;
    }

    private static void effect(LivingEntity e, MobEffect effect, int time, int level) {
        e.addEffect(new MobEffectInstance(effect, time, level));
    }

    // R
    private static void bullet(ServerPlayer p) {
        Util.sound(p, "bullet", 1.0F, 0.9F + p.getRandom().nextFloat() * 0.2F);
        ServerLevel level = p.serverLevel();
        Vec3 dir = p.getLookAngle();
        Vec3[] pos = {p.getEyePosition()};
        Tasks.add(p, 25, age -> {
            for (int i = 0; i < 6; i++) {
                pos[0] = pos[0].add(dir.scale(0.4));
                if (!level.getBlockState(BlockPos.containing(pos[0])).getCollisionShape(level,
                        BlockPos.containing(pos[0])).isEmpty()) return false;
                Util.particles(level, Util.dust(BLOOD, 1.2F), pos[0], 2, 0.05, 0.05, 0.05, 0);
                List<LivingEntity> hit = Util.around(p, pos[0].add(0, -0.8, 0), 1.3);
                if (!hit.isEmpty()) {
                    Util.hurt(p, hit.get(0), 8);
                    return false;
                }
            }
            return true;
        });
    }

    // Z
    private static boolean genjutsu(ServerPlayer p) {
        LivingEntity t = target(p, 32);
        if (t == null) return false;
        Util.sound(p, "genjutsu", 1.5F, 1.0F);
        effect(t, MobEffects.MOVEMENT_SLOWDOWN, 160, 6);
        effect(t, MobEffects.BLINDNESS, 160, 0);
        effect(t, MobEffects.CONFUSION, 200, 0);
        effect(t, MobEffects.WEAKNESS, 160, 2);
        ServerLevel level = p.serverLevel();
        Tasks.add(p, 160, age -> {
            if (!t.isAlive() || t.level() != level) return false;
            if (t instanceof Mob mob) mob.setTarget(null);
            if (age % 4 == 0) {
                double a = age * 0.25;
                Util.particles(level, Util.dust(BLOOD, 1F),
                        t.position().add(Math.cos(a) * 0.6, t.getBbHeight() + 0.3, Math.sin(a) * 0.6), 2, 0, 0, 0, 0);
            }
            return true;
        });
        return true;
    }

    // X: самонаводящийся дракон крови
    private static void dragon(ServerPlayer p) {
        Util.sound(p, "dragon", 2.0F, 1.0F);
        launchDragon(p, p.getEyePosition(), p.getLookAngle(), Util.lookTarget(p, 48));
    }

    // Shift+X: восемь драконов вырываются из кровавого кольца и ищут каждый свою цель
    private static void dragonStorm(ServerPlayer p) {
        Util.sound(p, "blood_storm", 3.0F, 1.0F);
        ServerLevel level = p.serverLevel();
        List<LivingEntity> targets = Util.around(p, p.position(), 32).stream()
                .filter(e -> e instanceof net.minecraft.world.entity.monster.Enemy
                        || e instanceof net.minecraft.world.entity.player.Player)
                .toList();
        p.displayClientMessage(Component.literal("Кровавая буря!"), true);
        Tasks.add(p, 24, age -> {
            double a = Math.PI * 2 * (age / 3) / 8;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            for (int i = 0; i < 40; i++) {
                double r = Math.PI * 2 * i / 40;
                Util.particles(level, Util.dust(BLOOD, 2F),
                        p.position().add(Math.cos(r) * 3, 0.2, Math.sin(r) * 3), 1, 0, 0, 0, 0);
            }
            if (age % 3 == 0) {
                LivingEntity target = targets.isEmpty() ? null : targets.get((age / 3) % targets.size());
                launchDragon(p, p.position().add(out.scale(3)).add(0, 0.5, 0),
                        out.add(0, 1.2, 0).normalize(), target);
            }
            return true;
        });
    }

    private static void launchDragon(ServerPlayer p, Vec3 start, Vec3 direction, LivingEntity first) {
        ServerLevel level = p.serverLevel();
        Vec3[] pos = {start};
        Vec3[] dir = {direction};
        Tasks.add(p, 60, age -> {
            if (first != null && first.isAlive()) {
                Vec3 want = first.getBoundingBox().getCenter().subtract(pos[0]).normalize();
                dir[0] = dir[0].scale(0.75).add(want.scale(0.25)).normalize();
            }
            for (int i = 0; i < 4; i++) {
                double wave = Math.sin((age * 4 + i) * 0.35) * 0.25;
                pos[0] = pos[0].add(dir[0].scale(0.3)).add(0, wave * 0.3, 0);
                Util.particles(level, Util.dust(i % 2 == 0 ? BLOOD : DARK, 3F), pos[0], 8, 0.25, 0.25, 0.25, 0);
            }
            List<LivingEntity> hit = Util.around(p, pos[0].add(0, -1, 0), 2.2);
            if (!hit.isEmpty()) {
                for (LivingEntity e : Util.around(p, pos[0], 4)) {
                    Util.hurt(p, e, 18);
                    p.heal(3);
                }
                Util.particles(level, Util.dust(BLOOD, 4F), pos[0], 150, 1.5, 1.5, 1.5, 0);
                Util.sound(level, pos[0], "impact", 1.5F, 1.4F);
                return false;
            }
            return true;
        });
    }

    // C
    private static void bloodMode(ServerPlayer p) {
        PlayerEyes.State s = PlayerEyes.state(p);
        s.bloodMode = !s.bloodMode;
        if (s.bloodMode) Util.sound(p, "blood_mode", 1.5F, 1.0F);
        p.displayClientMessage(Component.literal(s.bloodMode ? "Кровавый режим" : "Кровавый режим выключен"), true);
    }

    public static void bloodModeTick(ServerPlayer p) {
        if (p.tickCount % 10 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 1, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 1, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, false, false));
        }
        if (p.tickCount % 3 == 0) {
            Util.particles(p.serverLevel(), Util.dust(BLOOD, 1.2F), p.position().add(0, 1, 0), 3, 0.35, 0.6, 0.35, 0);
        }
    }

    // V
    private static boolean boil(ServerPlayer p) {
        LivingEntity t = target(p, 32);
        if (t == null) return false;
        Util.sound(t, "boil", 2.0F, 1.0F);
        ServerLevel level = p.serverLevel();
        Tasks.add(p, 31, age -> {
            if (!t.isAlive() || t.level() != level) return false;
            Vec3 c = t.getBoundingBox().getCenter();
            Util.particles(level, ParticleTypes.CLOUD, c, 3, 0.3, 0.5, 0.3, 0.02);
            Util.particles(level, Util.dust(BLOOD, 1.5F), c, 4, 0.3, 0.5, 0.3, 0);
            if (age == 30) {
                Util.sound(level, c, "impact", 2.0F, 1.2F);
                level.explode(p, c.x, c.y, c.z, 3.0F, Level.ExplosionInteraction.NONE);
                Util.hurt(p, t, 20);
            }
            return true;
        });
        return true;
    }

    // H
    private static void spikes(ServerPlayer p) {
        Util.sound(p, "spikes", 1.5F, 1.0F);
        ServerLevel level = p.serverLevel();
        float yaw = (float) Math.toRadians(p.getYRot() + 90);
        for (int row = -1; row <= 1; row++) {
            float a = yaw + row * 0.3F;
            for (int i = 1; i <= 14; i++) {
                double x = p.getX() + Math.cos(a) * i * 1.2;
                double z = p.getZ() + Math.sin(a) * i * 1.2;
                level.addFreshEntity(new EvokerFangs(level, x, p.getY(), z, a, i, p));
                Util.particles(level, Util.dust(BLOOD, 2F), new Vec3(x, p.getY() + 0.5, z), 6, 0.15, 0.5, 0.15, 0);
            }
        }
    }

    // J
    private static void lake(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 c = Util.lookPoint(p, 32);
        Util.sound(level, c, "lake", 2.5F, 1.0F);
        Tasks.add(p, 200, age -> {
            if (age % 4 == 0) {
                for (int i = 0; i < 60; i++) {
                    double r = Math.sqrt(p.getRandom().nextDouble()) * 8;
                    double a = p.getRandom().nextDouble() * Math.PI * 2;
                    Util.particles(level, Util.dust(i % 3 == 0 ? DARK : BLOOD, 2.5F),
                            c.add(Math.cos(a) * r, 0.15, Math.sin(a) * r), 1, 0, 0, 0, 0);
                }
            }
            if (age % 20 == 0) {
                for (LivingEntity e : Util.around(p, c, 8)) {
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 30, 2);
                    Util.hurt(p, e, 4);
                }
            }
            return true;
        });
    }

    // U: мобы начинают драться друг с другом
    private static boolean control(ServerPlayer p) {
        List<Mob> mobs = Util.around(p, p.position(), 16).stream()
                .filter(e -> e instanceof Mob).map(e -> (Mob) e).toList();
        if (mobs.size() < 2) {
            p.displayClientMessage(Component.literal("Рядом нужно минимум 2 моба"), true);
            return false;
        }
        Util.sound(p, "control", 2.0F, 1.0F);
        ServerLevel level = p.serverLevel();
        Tasks.add(p, 200, age -> {
            if (age % 10 == 0) {
                for (int i = 0; i < mobs.size(); i++) {
                    Mob mob = mobs.get(i);
                    if (!mob.isAlive()) continue;
                    for (int j = 1; j < mobs.size(); j++) {
                        Mob victim = mobs.get((i + j) % mobs.size());
                        if (victim.isAlive()) {
                            mob.setTarget(victim);
                            mob.setLastHurtByMob(victim);
                            break;
                        }
                    }
                    Util.particles(level, Util.dust(BLOOD, 1F),
                            mob.position().add(0, mob.getBbHeight() + 0.3, 0), 4, 0.2, 0.1, 0.2, 0);
                }
            }
            return true;
        });
        return true;
    }

    // I
    private static void bloodSense(ServerPlayer p) {
        Util.sound(p, "blood_sense", 1.0F, 1.0F);
        LivingEntity looked = Util.lookTarget(p, 48);
        for (LivingEntity e : Util.around(p, p.position(), 48)) effect(e, MobEffects.GLOWING, 200, 0);
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, false, false));
        if (looked != null) {
            p.displayClientMessage(Component.literal(looked.getName().getString() + ": "
                    + (int) Math.ceil(looked.getHealth()) + " / " + (int) looked.getMaxHealth() + " HP"), true);
        }
    }
}
