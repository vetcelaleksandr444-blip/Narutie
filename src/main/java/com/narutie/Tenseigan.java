package com.narutie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class Tenseigan {
    private Tenseigan() {}

    private static final int GREEN = 0x3CFF6A, GOLD = 0xFFD84A, CYAN = 0x8FE8FF;

    public static boolean use(ServerPlayer p, int slot) {
        switch (slot) {
            case 0 -> pull(p);
            case 1 -> push(p);
            case 2 -> meteors(p);
            case 3 -> chakra(p);
            case 4 -> orbs(p);
            case 5 -> sword(p);
            case 6 -> ring(p);
            case 7 -> { return cage(p); }
            case 8 -> sense(p);
            case Eye.SLOT_MOONFALL -> moonfall(p);
            case Eye.SLOT_RESTORE -> restore(p);
            case Eye.SLOT_PUPPETS -> puppets(p);
            default -> { return false; }
        }
        return true;
    }

    // R
    private static void pull(ServerPlayer p) {
        Util.sound(p, "pull", 1.2F, 1.0F);
        Vec3 anchor = p.position().add(p.getLookAngle().scale(3)).add(0, 1, 0);
        Vec3 look = p.getLookAngle();
        for (LivingEntity e : Util.around(p, p.position(), 24)) {
            Vec3 to = e.position().subtract(p.position()).normalize();
            if (to.dot(look) < 0.5) continue;
            Vec3 v = anchor.subtract(e.position()).scale(0.22).add(0, 0.2, 0);
            Util.push(e, v.length() > 3 ? v.normalize().scale(3) : v);
        }
        for (int i = 1; i <= 24; i++) {
            Util.particles(p.serverLevel(), ParticleTypes.REVERSE_PORTAL,
                    p.getEyePosition().add(look.scale(i)), 6, 0.3, 0.3, 0.3, 0.05);
        }
    }

    // Z
    private static void push(ServerPlayer p) {
        Util.sound(p, "push", 2.0F, 1.0F);
        for (LivingEntity e : Util.around(p, p.position(), 14)) {
            Vec3 dir = e.position().subtract(p.position()).normalize();
            Util.push(e, dir.scale(2.6).add(0, 0.6, 0));
            Util.hurt(p, e, 10);
        }
        ServerLevel level = p.serverLevel();
        Vec3 c = p.position().add(0, 1, 0);
        Tasks.add(p, 8, age -> {
            double r = 2 + age * 1.6;
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2 * i / 48;
                Util.particles(level, Util.dust(CYAN, 2F), c.add(Math.cos(a) * r, 0, Math.sin(a) * r), 1, 0, 0.4, 0, 0);
            }
            Util.particles(level, ParticleTypes.CLOUD, c, 10, r / 3, 0.5, r / 3, 0.05);
            return true;
        });
    }

    // X: обломки с орбиты
    private static void meteors(ServerPlayer p) {
        Vec3 target = Util.lookPoint(p, 80);
        Util.sound(p, "meteor", 2.0F, 1.0F);
        Util.sound(p.serverLevel(), target, "meteor", 3.0F, 0.8F);
        RandomSource random = p.getRandom();
        Tasks.add(p, 40, age -> {
            if (age % 3 == 0) {
                Vec3 hit = target.add((random.nextDouble() - 0.5) * 14, 0, (random.nextDouble() - 0.5) * 14);
                meteor(p, hit, 2.0F, 12);
            }
            return true;
        });
    }

    // Shift+X: управление луной - призывает ночь и роняет огромный осколок
    private static void moonfall(ServerPlayer p) {
        if (MoonAwakening.awakened(p)) {
            awakenedMoon(p);
            return;
        }
        ServerLevel level = p.serverLevel();
        if (level.dimension() == Level.OVERWORLD) {
            level.setDayTime(level.getDayTime() / 24000 * 24000 + 18000);
        }
        Vec3 target = Util.lookPoint(p, 80);
        Util.sound(p, "meteor", 4.0F, 0.6F);
        p.displayClientMessage(Component.literal("Луна падает..."), true);
        Tasks.add(p, 30, age -> {
            if (age == 20) {
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        meteor(p, target.add(x * 1.5, 0, z * 1.5), x == 0 && z == 0 ? 7.0F : 2.5F,
                                x == 0 && z == 0 ? 60 : 15);
                    }
                }
            }
            return true;
        });
    }

    // после 50 жителей: вместо осколков падает целая луна
    private static void awakenedMoon(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (level.dimension() == Level.OVERWORLD) {
            level.setDayTime(level.getDayTime() / 24000 * 24000 + 18000);
        }
        Vec3 target = Util.lookPoint(p, 128);
        MoonEntity moon = Narutie.MOON.get().create(level);
        if (moon == null) return;
        moon.setup(p, target.y);
        moon.setPos(target.x, target.y + 70, target.z);
        level.addFreshEntity(moon);
        Util.sound(p, "meteor", 4.0F, 0.4F);
        Util.sound(p, "awaken", 2.0F, 0.6F);
        p.displayClientMessage(Component.literal("ЛУНА ПАДАЕТ!"), true);
    }

    private static void meteor(ServerPlayer p, Vec3 target, float power, float damage) {
        ServerLevel level = p.serverLevel();
        int startY = (int) Math.min(target.y + 35, level.getMaxBuildHeight() - 2);
        BlockPos start = BlockPos.containing(target.x, startY, target.z);
        if (!level.isLoaded(start) || !level.isEmptyBlock(start)) {
            explode(p, target, power, damage);
            return;
        }
        BlockState rock = p.getRandom().nextBoolean()
                ? Blocks.END_STONE.defaultBlockState() : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        FallingBlockEntity falling = FallingBlockEntity.fall(level, start, rock);
        falling.disableDrop();
        Util.push(falling, new Vec3(0, -1.2, 0));
        Vec3[] last = {falling.position()};
        Tasks.add(new Tasks.Task() {
            @Override
            public boolean tick(int age) {
                if (!falling.isRemoved() && !falling.onGround() && age < 100) {
                    last[0] = falling.position();
                    Util.particles(level, ParticleTypes.FLAME, last[0].add(0, 1, 0), 6, 0.3, 0.6, 0.3, 0.01);
                    Util.particles(level, ParticleTypes.LARGE_SMOKE, last[0].add(0, 2, 0), 3, 0.2, 0.6, 0.2, 0.01);
                    return true;
                }
                falling.discard();
                if (p.serverLevel() == level && !p.hasDisconnected()) explode(p, last[0], power, damage);
                return false;
            }
        });
    }

    private static void explode(ServerPlayer p, Vec3 at, float power, float damage) {
        ServerLevel level = p.serverLevel();
        Util.sound(level, at, "impact", 3.0F, 0.9F + p.getRandom().nextFloat() * 0.2F);
        level.explode(p, at.x, at.y, at.z, power, Level.ExplosionInteraction.NONE);
        for (LivingEntity e : Util.around(p, at, power + 2)) Util.hurt(p, e, damage);
        int r = (int) Math.ceil(power * 0.8F);
        BlockPos center = BlockPos.containing(at.x, at.y - 0.5, at.z);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            if (pos.distSqr(center) <= r * r) Util.breakBlock(p, level, pos);
        }
    }

    // C
    private static void chakra(ServerPlayer p) {
        PlayerEyes.State s = PlayerEyes.state(p);
        s.chakraMode = !s.chakraMode;
        PlayerEyes.setFlight(p, s.chakraMode);
        if (s.chakraMode) Util.sound(p, "chakra", 1.5F, 1.0F);
        p.displayClientMessage(Component.literal(s.chakraMode ? "Режим чакры Тенсейгана" : "Режим чакры выключен"), true);
    }

    /** Вызывается каждый тик, пока режим чакры включён. */
    public static void chakraTick(ServerPlayer p) {
        if (p.tickCount % 10 == 0) {
            buff(p, MobEffects.DAMAGE_BOOST, 40, 2);
            buff(p, MobEffects.MOVEMENT_SPEED, 40, 2);
            buff(p, MobEffects.JUMP, 40, 2);
            buff(p, MobEffects.DIG_SPEED, 40, 1);
            buff(p, MobEffects.DAMAGE_RESISTANCE, 40, 1);
            buff(p, MobEffects.SLOW_FALLING, 40, 0);
            PlayerEyes.setFlight(p, true);
        }
        ServerLevel level = p.serverLevel();
        for (int i = 0; i < 4; i++) {
            double a = p.tickCount * 0.3 + i * Math.PI / 2;
            double y = (p.tickCount * 0.08 + i * 0.5) % 2.2;
            Util.particles(level, Util.dust(i % 2 == 0 ? GREEN : CYAN, 1.3F),
                    p.position().add(Math.cos(a) * 0.7, y, Math.sin(a) * 0.7), 2, 0.05, 0.1, 0.05, 0);
        }
    }

    private static void buff(ServerPlayer p, net.minecraft.world.effect.MobEffect effect, int time, int level) {
        p.addEffect(new MobEffectInstance(effect, time, level, false, false));
    }

    // V
    private static void orbs(ServerPlayer p) {
        PlayerEyes.State s = PlayerEyes.state(p);
        s.orbs = !s.orbs;
        if (s.orbs) Util.sound(p, "orbs", 1.2F, 1.0F);
        p.displayClientMessage(Component.literal(s.orbs ? "Шары Поиска Истины: 9" : "Шары убраны"), true);
    }

    /** Шары крутятся за спиной и сами бьют ближайших враждебных мобов. */
    public static void orbsTick(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3[] orbs = new Vec3[9];
        for (int i = 0; i < 9; i++) {
            double a = p.tickCount * 0.08 + Math.PI * 2 * i / 9;
            orbs[i] = p.position().add(Math.cos(a) * 1.8, 1.3 + Math.sin(a * 2) * 0.3, Math.sin(a) * 1.8);
            if (p.tickCount % 2 == 0) {
                Util.particles(level, Util.dust(GREEN, 1.6F), orbs[i], 3, 0.04, 0.04, 0.04, 0);
            }
        }
        if (p.tickCount % 25 != 0) return;
        List<LivingEntity> targets = Util.around(p, p.position(), 16).stream()
                .filter(e -> e instanceof Enemy && p.hasLineOfSight(e)).limit(3).toList();
        int i = 0;
        for (LivingEntity target : targets) {
            beam(level, orbs[(p.tickCount / 25 + i++ * 3) % 9], target.getBoundingBox().getCenter(), GREEN);
            Util.hurt(p, target, 6);
        }
        if (!targets.isEmpty()) Util.sound(p, "orbs", 0.4F, 1.7F);
    }

    private static void beam(ServerLevel level, Vec3 from, Vec3 to, int color) {
        Vec3 d = to.subtract(from);
        int steps = (int) (d.length() * 3);
        for (int i = 0; i <= steps; i++) {
            Util.particles(level, Util.dust(color, 1F), from.add(d.scale((double) i / Math.max(steps, 1))), 1, 0, 0, 0, 0);
        }
    }

    // H: золотой меч
    private static void sword(ServerPlayer p) {
        Util.sound(p, "sword", 2.0F, 1.0F);
        ServerLevel level = p.serverLevel();
        Vec3 from = p.getEyePosition().add(0, -0.3, 0);
        Vec3 dir = p.getLookAngle();
        Vec3 side = dir.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(dir).normalize();
        Set<LivingEntity> done = new HashSet<>();
        for (double d = 2; d <= 48; d += 0.5) {
            Vec3 at = from.add(dir.scale(d));
            for (double h = -2; h <= 2; h += 0.5) {
                Vec3 point = at.add(up.scale(h));
                Util.particles(level, Util.dust(GOLD, 2F), point, 1, 0, 0, 0, 0);
                BlockPos pos = BlockPos.containing(point);
                if (level.isLoaded(pos)) Util.breakBlock(p, level, pos);
            }
            for (LivingEntity e : Util.around(p, at, 3)) {
                if (done.add(e)) Util.hurt(p, e, 30);
            }
        }
        Util.particles(level, ParticleTypes.FLASH, from.add(dir.scale(3)), 1, 0, 0, 0, 0);
    }

    // J: Гинрин Тенсейхо - летящий вихрь колец
    private static void ring(ServerPlayer p) {
        Util.sound(p, "ring", 2.0F, 1.0F);
        ServerLevel level = p.serverLevel();
        Vec3 from = p.getEyePosition();
        Vec3 dir = p.getLookAngle();
        Vec3 a = dir.cross(new Vec3(0, 1, 0));
        a = a.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : a.normalize();
        Vec3 side = a, up = a.cross(dir).normalize();
        Tasks.add(p, 30, age -> {
            Vec3 c = from.add(dir.scale(2 + age * 1.2));
            double r = 1.5 + age * 0.12;
            for (int i = 0; i < 28; i++) {
                double t = Math.PI * 2 * i / 28 + age * 0.5;
                Vec3 point = c.add(side.scale(Math.cos(t) * r)).add(up.scale(Math.sin(t) * r));
                Util.particles(level, Util.dust(i % 4 == 0 ? 0xFFFFFF : CYAN, 1.6F), point, 1, 0, 0, 0, 0);
            }
            if (age % 3 == 0) {
                Util.particles(level, ParticleTypes.SWEEP_ATTACK, c, 4, r / 2, r / 2, r / 2, 0);
                for (LivingEntity e : Util.around(p, c, r + 1)) {
                    Util.hurt(p, e, 8);
                    Util.push(e, dir.scale(1.2).add(0, 0.35, 0));
                }
            }
            return true;
        });
    }

    // U
    private static boolean cage(ServerPlayer p) {
        LivingEntity target = Util.lookTarget(p, 40);
        if (target == null) {
            p.displayClientMessage(Component.literal("Нет цели"), true);
            return false;
        }
        Util.sound(target, "cage", 1.5F, 1.0F);
        ServerLevel level = p.serverLevel();
        Vec3 hold = target.position();
        Tasks.add(p, 100, age -> {
            if (!target.isAlive() || target.level() != level) return false;
            target.teleportTo(hold.x, hold.y, hold.z);
            Util.push(target, Vec3.ZERO);
            target.fallDistance = 0;
            double h = target.getBbHeight() + 0.4;
            double w = target.getBbWidth() / 2 + 0.6;
            for (int i = 0; i < 9; i++) {
                double a = Math.PI * 2 * i / 9 + age * 0.05;
                for (double y = 0; y <= h; y += 0.45) {
                    if (age % 4 == 0) {
                        Util.particles(level, Util.dust(GREEN, 1F),
                                hold.add(Math.cos(a) * w, y, Math.sin(a) * w), 1, 0, 0, 0, 0);
                    }
                }
            }
            if (age % 20 == 0) Util.hurt(p, target, 4);
            return true;
        });
        return true;
    }

    // I: дальнее сканирование
    private static void sense(ServerPlayer p) {
        Util.sound(p, "sense", 1.0F, 1.0F);
        List<LivingEntity> found = p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(128), e -> e != p && e.isAlive() && !e.isSpectator());
        for (LivingEntity e : found) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
        buff(p, MobEffects.NIGHT_VISION, 600, 0);
        p.displayClientMessage(Component.literal("Обнаружено существ: " + found.size()), true);
        for (ServerPlayer other : p.serverLevel().players()) {
            if (other != p && !other.isSpectator()) {
                p.sendSystemMessage(Component.literal("Сенсорика: " + other.getGameProfile().getName()
                        + " - " + (int) p.distanceTo(other) + " м"));
            }
        }
    }

    // Shift+V: восстановление всего, что разрушили твои скиллы
    private static void restore(ServerPlayer p) {
        Util.sound(p, "restore", 2.0F, 1.0F);
        int count = Util.restore(p);
        p.displayClientMessage(Component.literal("Восстановлено блоков: " + count), true);
    }

    // Shift+I: марионетки
    private static void puppets(ServerPlayer p) {
        Util.sound(p, "puppet", 1.5F, 1.0F);
        ServerLevel level = p.serverLevel();
        for (int i = 0; i < 3; i++) {
            IronGolem golem = EntityType.IRON_GOLEM.create(level);
            if (golem == null) continue;
            double a = Math.PI * 2 * i / 3;
            golem.moveTo(p.getX() + Math.cos(a) * 3, p.getY(), p.getZ() + Math.sin(a) * 3, p.getYRot(), 0);
            golem.setPlayerCreated(true);
            golem.addTag(Util.PUPPET_TAG);
            golem.setCustomName(Component.literal("Марионетка " + p.getGameProfile().getName()));
            level.addFreshEntity(golem);
            Util.particles(level, ParticleTypes.POOF, golem.position().add(0, 1, 0), 30, 0.5, 1, 0.5, 0.05);
            Tasks.add(new Tasks.Task() {
                @Override
                public boolean tick(int age) {
                    if (!golem.isAlive()) return false;
                    if (age >= 1200 || p.hasDisconnected() || !p.isAlive() || p.serverLevel() != level) {
                        golem.discard();
                        return false;
                    }
                    if (age % 20 == 0) {
                        Util.around(p, golem.position(), 20).stream()
                                .filter(e -> e instanceof Enemy)
                                .findFirst().ifPresent(golem::setTarget);
                    }
                    return true;
                }
            });
        }
    }
}
