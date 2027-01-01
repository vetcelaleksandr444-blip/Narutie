package com.narutie.hawkseye;

import com.narutie.Eye;
import com.narutie.Narutie;
import com.narutie.Net;
import com.narutie.PlayerEyes;
import com.narutie.Tasks;
import com.narutie.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** «Ястребиный глаз»: вся серверная логика. */
@Mod.EventBusSubscriber(modid = Narutie.ID)
public final class HawkEye {
    private HawkEye() {}

    // номера кнопок общего пакета скиллов: R=0 Z=1 X=2 C=3 V=4 H=5 J=6 U=7 I=8
    private static final int KEY_Z = 1, KEY_X = 2, KEY_V = 4, KEY_U = 7, KEY_I = 8;
    /** Слоты скиллов с Shift. */
    public static final int SHIFT_U = 9, SHIFT_I = 10, SHIFT_Z = 11, SHIFT_V = 12;

    private static final int COLOR = 0xFFB020;
    private static final String VOLLEY_TAG = "narutie_volley";

    private static final class State {
        long dodgeUntil, meleeUntil, invulnerableUntil, critUntil, nextDodge;
        float critMultiplier;
        boolean critIgnoresArmor;
        int straightShots;
        boolean nightVision;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Крит с игнором брони: жертва -> урон, который надо восстановить после брони. */
    private static final Map<UUID, Float> PIERCING = new HashMap<>();

    private static State state(ServerPlayer p) {
        return STATES.computeIfAbsent(p.getUUID(), id -> new State());
    }

    private static boolean active(ServerPlayer p) {
        return PlayerEyes.isOn(p) && PlayerEyes.current(p) == Eye.HAWK;
    }

    private static long now(ServerPlayer p) {
        return p.server.getTickCount();
    }

    public static int shiftSlot(int key, boolean shift) {
        if (!shift) return key;
        return switch (key) {
            case KEY_U -> SHIFT_U;
            case KEY_I -> SHIFT_I;
            case KEY_Z -> SHIFT_Z;
            case KEY_V -> SHIFT_V;
            default -> key;
        };
    }

    /** Клавиша Y. */
    public static void toggle(ServerPlayer p) {
        if (!PlayerEyes.has(p, Eye.HAWK)) {
            p.displayClientMessage(Component.literal("Ястребиный глаз не пробуждён"), true);
        } else if (active(p)) {
            PlayerEyes.toggle(p);
        } else {
            PlayerEyes.activate(p, Eye.HAWK);
        }
    }

    public static boolean use(ServerPlayer p, int slot) {
        return switch (slot) {
            case KEY_U -> dodgeMode(p, 10, false);
            case SHIFT_U -> dodgeMode(p, 20, true);
            case KEY_I -> mark(p, 40, 3F, false);
            case SHIFT_I -> mark(p, 80, 5F, true);
            case KEY_Z -> straight(p);
            case SHIFT_Z -> volley(p);
            case KEY_X -> dash(p);
            case KEY_V -> ultimate(p);
            case SHIFT_V -> resetCooldowns(p);
            default -> false;
        };
    }

    private static void say(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    private static void buff(ServerPlayer p, MobEffect effect, int time, int level) {
        p.addEffect(new MobEffectInstance(effect, time, level, false, false));
    }

    // ---- U ----

    private static boolean dodgeMode(ServerPlayer p, int seconds, boolean melee) {
        State s = state(p);
        s.dodgeUntil = now(p) + seconds * 20L;
        if (melee) s.meleeUntil = s.dodgeUntil;
        Util.sound(p, "hawk_dodge", 1.0F, 1.0F);
        say(p, melee ? "Уклонение и контратака: " + seconds + " с" : "Авто-уклонение: " + seconds + " с");
        return true;
    }

    /** Рывок вбок от направления угрозы, в свободную сторону. */
    private static void sidestep(ServerPlayer p, Vec3 threatDirection) {
        Vec3 side = threatDirection.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 0.001 ? new Vec3(1, 0, 0) : side.normalize();
        if (p.getRandom().nextBoolean()) side = side.scale(-1);
        if (!p.serverLevel().noCollision(p, p.getBoundingBox().move(side.scale(1.5)))) side = side.scale(-1);
        Util.push(p, side.scale(0.9).add(0, 0.15, 0));
        Util.sound(p, "hawk_dodge", 0.8F, 1.3F);
        Util.particles(p.serverLevel(), ParticleTypes.CLOUD, p.position().add(0, 0.5, 0), 10, 0.2, 0.3, 0.2, 0.05);
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (!active(p)) {
            if (s != null) clear(p, s);
            return;
        }
        s = state(p);
        if (p.tickCount % 20 == 0 || !s.nightVision) {
            buff(p, MobEffects.NIGHT_VISION, 400, 0);
            s.nightVision = true;
        }
        if (s.dodgeUntil <= now(p) || s.nextDodge > now(p)) return;

        for (Projectile shot : p.serverLevel().getEntitiesOfClass(Projectile.class,
                p.getBoundingBox().inflate(8), x -> x.getOwner() != p)) {
            Vec3 velocity = shot.getDeltaMovement();
            if (velocity.lengthSqr() < 0.04) continue;
            Vec3 toMe = p.getBoundingBox().getCenter().subtract(shot.position());
            // летит в нашу сторону и пройдёт рядом
            double along = toMe.dot(velocity.normalize());
            if (along > 0 && toMe.subtract(velocity.normalize().scale(along)).length() < 1.6) {
                sidestep(p, velocity.normalize());
                s.nextDodge = now(p) + 8;
                break;
            }
        }
    }

    private static void clear(ServerPlayer p, State s) {
        if (s.nightVision) p.removeEffect(MobEffects.NIGHT_VISION);
        STATES.remove(p.getUUID());
    }

    @SubscribeEvent
    public static void attacked(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !active(p)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        State s = state(p);
        if (s.invulnerableUntil > now(p)) {
            event.setCanceled(true);
            return;
        }
        boolean isProjectile = event.getSource().is(DamageTypeTags.IS_PROJECTILE);
        if (isProjectile && s.dodgeUntil > now(p)) {
            event.setCanceled(true);
            return;
        }
        // ближняя атака: прямой источник урона и есть атакующий
        if (!isProjectile && s.meleeUntil > now(p)
                && event.getSource().getDirectEntity() instanceof LivingEntity attacker && attacker != p
                && event.getSource().getEntity() == attacker && p.getRandom().nextFloat() < 0.7F) {
            event.setCanceled(true);
            sidestep(p, attacker.position().subtract(p.position()).normalize());
            Util.hurt(p, attacker, 8);
            Util.particles(p.serverLevel(), ParticleTypes.SWEEP_ATTACK,
                    attacker.getBoundingBox().getCenter(), 1, 0, 0, 0, 0);
            say(p, "Контратака!");
        }
    }

    // ---- I ----

    private static boolean mark(ServerPlayer p, int radius, float multiplier, boolean ignoreArmor) {
        List<LivingEntity> enemies = Util.around(p, p.position(), radius).stream()
                .filter(e -> e instanceof Enemy || e instanceof Player).toList();
        for (LivingEntity e : enemies) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0, false, false));
        State s = state(p);
        s.critMultiplier = multiplier;
        s.critIgnoresArmor = ignoreArmor;
        s.critUntil = now(p) + 600;
        Util.sound(p, "hawk_mark", 1.0F, ignoreArmor ? 0.8F : 1.0F);
        say(p, "Целей отмечено: " + enemies.size() + ". Следующий удар x" + (int) multiplier);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void crit(LivingHurtEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || p == event.getEntity() || !active(p)) return;
        State s = state(p);
        if (s.critUntil <= now(p)) return;
        float boosted = event.getAmount() * s.critMultiplier;
        event.setAmount(boosted);
        if (s.critIgnoresArmor) PIERCING.put(event.getEntity().getUUID(), boosted);
        s.critUntil = 0;
        LivingEntity target = event.getEntity();
        Util.particles(p.serverLevel(), ParticleTypes.CRIT, target.getBoundingBox().getCenter(), 40, 0.3, 0.5, 0.3, 0.4);
        Util.sound(target, "hawk_shot", 1.0F, 1.4F);
        say(p, "Критический удар!");
    }

    /** Срабатывает после расчёта брони: возвращаем полный урон. */
    @SubscribeEvent
    public static void ignoreArmor(LivingDamageEvent event) {
        Float full = PIERCING.remove(event.getEntity().getUUID());
        if (full != null && full > event.getAmount()) event.setAmount(full);
    }

    // ---- Z ----

    private static boolean straight(ServerPlayer p) {
        state(p).straightShots = 5;
        Util.sound(p, "hawk_mark", 1.0F, 1.4F);
        say(p, "Следующие 5 выстрелов: по прямой и сквозь щиты");
        return true;
    }

    @SubscribeEvent
    public static void arrowFired(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk()
                || !(event.getEntity() instanceof AbstractArrow arrow)
                || !(arrow.getOwner() instanceof ServerPlayer p)
                || arrow.getTags().contains(VOLLEY_TAG) || !active(p)) return;
        State s = state(p);
        if (s.straightShots <= 0) return;
        s.straightShots--;
        arrow.setNoGravity(true);
        // пробивающие стрелы проходят сквозь щиты
        arrow.setPierceLevel((byte) Math.max(arrow.getPierceLevel(), 4));
        Util.sound(p, "hawk_shot", 1.0F, 1.0F);
        say(p, "Прямых выстрелов осталось: " + s.straightShots);
        // без гравитации стрела в небе летела бы бесконечно
        Tasks.add(age -> {
            if (arrow.isRemoved()) return false;
            if (age < 200) return true;
            arrow.discard();
            return false;
        });
    }

    private static boolean volley(ServerPlayer p) {
        List<LivingEntity> targets = Util.around(p, p.position(), 80).stream()
                .filter(e -> e.hasEffect(MobEffects.GLOWING)).toList();
        if (targets.isEmpty()) {
            say(p, "Нет подсвеченных целей: сначала I");
            return false;
        }
        ServerLevel level = p.serverLevel();
        Util.sound(p, "hawk_ult", 1.5F, 1.3F);
        Tasks.add(p, 30, age -> {
            if (age % 2 == 0) homingArrow(p, level, targets.get((age / 2) % targets.size()));
            return true;
        });
        return true;
    }

    private static void homingArrow(ServerPlayer p, ServerLevel level, LivingEntity target) {
        Arrow arrow = new Arrow(level, p);
        arrow.addTag(VOLLEY_TAG);
        arrow.setBaseDamage(3.0);
        arrow.setNoGravity(true);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        Vec3 spread = p.getLookAngle().add((p.getRandom().nextDouble() - 0.5) * 0.8,
                p.getRandom().nextDouble() * 0.6, (p.getRandom().nextDouble() - 0.5) * 0.8).normalize();
        arrow.shoot(spread.x, spread.y, spread.z, 1.8F, 0);
        level.addFreshEntity(arrow);
        Util.sound(p, "hawk_shot", 0.5F, 1.2F);
        Tasks.add(age -> {
            if (arrow.isRemoved()) return false;
            if (age > 100) {
                arrow.discard();
                return false;
            }
            if (age > 3 && target.isAlive() && target.level() == level) {
                Vec3 want = target.getBoundingBox().getCenter().subtract(arrow.position());
                if (want.length() < 3) target.invulnerableTime = 0;
                Util.push(arrow, arrow.getDeltaMovement().normalize().scale(0.5)
                        .add(want.normalize().scale(0.5)).normalize().scale(1.8));
            }
            if (age % 2 == 0) {
                Util.particles(level, Util.dust(COLOR, 0.8F), arrow.position(), 1, 0, 0, 0, 0);
            }
            return true;
        });
    }

    // ---- X ----

    private static boolean dash(ServerPlayer p) {
        Util.push(p, p.getLookAngle().scale(2.0).add(0, 0.15, 0));
        p.fallDistance = 0;
        state(p).invulnerableUntil = now(p) + 12;
        Util.sound(p, "hawk_dash", 1.0F, 1.0F);
        Util.particles(p.serverLevel(), ParticleTypes.POOF, p.position().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.1);
        return true;
    }

    // ---- V ----

    private static boolean ultimate(ServerPlayer p) {
        State s = state(p);
        long end = now(p) + 300;
        s.dodgeUntil = end;
        s.meleeUntil = end;
        s.critUntil = end;
        s.critMultiplier = 5F;
        s.critIgnoresArmor = true;
        s.straightShots = 5;
        for (LivingEntity e : Util.around(p, p.position(), 80)) {
            if (e instanceof Enemy || e instanceof Player) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0, false, false));
            }
        }
        buff(p, MobEffects.MOVEMENT_SPEED, 300, 2);
        buff(p, MobEffects.JUMP, 300, 1);
        buff(p, MobEffects.DAMAGE_BOOST, 300, 1);
        buff(p, MobEffects.DIG_SPEED, 300, 1);
        Util.sound(p, "hawk_ult", 2.0F, 1.0F);
        Util.particles(p.serverLevel(), Util.dust(COLOR, 2F), p.position().add(0, 1, 0), 100, 0.8, 1.0, 0.8, 0);
        Net.sendActivate(p, Eye.HAWK); // вспышка и прокрут глаза
        return true;
    }

    /** Shift+V: сбрасывает перезарядку всех скиллов всех глаз (свою ставит Skills после этого). */
    private static boolean resetCooldowns(ServerPlayer p) {
        long[] ready = PlayerEyes.state(p).readyAt;
        int own = Eye.HAWK.ordinal() * Eye.SLOTS + SHIFT_V;
        for (int i = 0; i < ready.length; i++) {
            if (i != own) ready[i] = 0;
        }
        Util.sound(p, "hawk_reset", 1.5F, 1.0F);
        say(p, "Перезарядка всех скиллов сброшена");
        return true;
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        STATES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        STATES.clear();
        PIERCING.clear();
    }
}
