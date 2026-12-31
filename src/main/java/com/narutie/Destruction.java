package com.narutie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Волшебные глаза разрушения: четыре формы. */
@Mod.EventBusSubscriber(modid = Narutie.ID)
public final class Destruction {
    private Destruction() {}

    public static final String[] FORMS = {"Глаза разрушения", "Лиловые глаза разрушения",
            "Глаза хаотического разрушения", "Божественные глаза апокалипсиса"};
    private static final int[] COLORS = {0xE0102A, 0xA020F0, 0x5A0A78, 0xFF5A20};
    private static final int BLACK = 0x08000C;

    public static boolean use(ServerPlayer p, int slot) {
        return switch (slot) {
            case 0 -> gaze(p);
            case 1 -> sleep(p);
            case 2 -> nullify(p);
            case 3 -> field(p);
            case 4 -> matter(p);
            case 5 -> nextForm(p);
            case 6 -> need(p, 2) && breakWeapon(p);
            case 7 -> need(p, 3) && erase(p);
            case 8 -> need(p, 4) && apocalypse(p);
            default -> false;
        };
    }

    // ---- формы ----

    public static int form(ServerPlayer p) {
        return Math.max(1, PlayerEyes.data(p).getInt("narutieForm"));
    }

    public static int maxForm(ServerPlayer p) {
        return Math.max(1, PlayerEyes.data(p).getInt("narutieMaxForm"));
    }

    private static int color(ServerPlayer p) {
        return COLORS[form(p) - 1];
    }

    public static void setForm(ServerPlayer p, int form) {
        PlayerEyes.data(p).putInt("narutieMaxForm", Math.max(form, maxForm(p)));
        PlayerEyes.data(p).putInt("narutieForm", form);
        Util.sound(p, "dest_form", 1.5F, 1.15F - form * 0.12F);
        Util.particles(p.serverLevel(), Util.dust(COLORS[form - 1], 2F), p.position().add(0, 1, 0), 80, 0.6, 0.9, 0.6, 0);
        p.displayClientMessage(Component.literal(FORMS[form - 1]), true);
        PlayerEyes.sync(p);
    }

    private static boolean nextForm(ServerPlayer p) {
        int max = maxForm(p);
        if (max == 1) {
            p.displayClientMessage(Component.literal("Лиловые глаза открываются после 25 убийств"), true);
            return false;
        }
        setForm(p, form(p) % max + 1);
        Net.sendActivate(p, Eye.DESTRUCTION);
        return true;
    }

    private static boolean need(ServerPlayer p, int form) {
        if (form(p) >= form) return true;
        p.displayClientMessage(Component.literal("Нужна форма: " + FORMS[form - 1] + " (H)"), true);
        return false;
    }

    /** 25 убийств: лиловые; 100 или Визер: хаос; 200, Варден или Дракон: апокалипсис. */
    @SubscribeEvent
    public static void kill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || !(event.getEntity() instanceof Mob victim)
                || !PlayerEyes.isOn(p) || PlayerEyes.current(p) != Eye.DESTRUCTION) return;
        CompoundTag data = PlayerEyes.data(p);
        int kills = data.getInt("narutieDestKills") + 1;
        data.putInt("narutieDestKills", kills);
        int unlocked = kills >= 200 ? 4 : kills >= 100 ? 3 : kills >= 25 ? 2 : 1;
        if (victim instanceof WitherBoss) unlocked = Math.max(unlocked, 3);
        if (victim instanceof Warden || victim instanceof EnderDragon) unlocked = 4;
        if (unlocked > maxForm(p)) {
            setForm(p, unlocked);
            Util.sound(p, "awaken", 1.5F, 0.6F);
            Net.sendActivate(p, Eye.DESTRUCTION);
        }
    }

    // ---- святое и равное по силе ----

    /** Боссы и незеритовое снаряжение не уничтожаются мгновенно. */
    private static boolean isHoly(LivingEntity e) {
        if (e instanceof EnderDragon || e instanceof WitherBoss || e instanceof Warden) return true;
        if (e.getMainHandItem().is(Items.NETHERITE_SWORD) || e.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return true;
        return e.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ArmorItem armor
                && armor.getMaterial() == ArmorMaterials.NETHERITE;
    }

    /** Подавление святой силы: постоянный урон, пока хватает сытости. */
    private static void suppress(ServerPlayer p, LivingEntity target, float perSecond) {
        ServerLevel level = p.serverLevel();
        p.displayClientMessage(Component.literal("Святая сила сопротивляется: идёт подавление"), true);
        Tasks.add(p, 200, age -> {
            if (!target.isAlive() || target.level() != level) return false;
            if (!p.isCreative() && p.getFoodData().getFoodLevel() <= 4) {
                p.displayClientMessage(Component.literal("Не хватает сил на подавление"), true);
                return false;
            }
            if (age % 4 == 0) line(level, p.getEyePosition().add(0, -0.3, 0), target.getBoundingBox().getCenter(), color(p));
            if (age % 20 == 0) {
                Util.hurt(p, target, perSecond);
                p.causeFoodExhaustion(6F);
            }
            return true;
        });
    }

    // ---- скиллы ----

    /** Все враги в поле зрения. */
    private static List<LivingEntity> inSight(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        return Util.around(p, p.position(), range).stream()
                .filter(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > 0.75
                        && p.hasLineOfSight(e))
                .toList();
    }

    private static void line(ServerLevel level, Vec3 from, Vec3 to, int color) {
        Vec3 d = to.subtract(from);
        int steps = Math.max(1, (int) (d.length() * 2));
        for (int i = 1; i <= steps; i++) {
            Util.particles(level, Util.dust(i % 3 == 0 ? BLACK : color, 1F), from.add(d.scale((double) i / steps)),
                    1, 0, 0, 0, 0);
        }
    }

    private static void add(LivingEntity e, MobEffect effect, int time, int level) {
        e.addEffect(new MobEffectInstance(effect, time, level));
    }

    private static Mob nearestMob(ServerPlayer p, double range) {
        LivingEntity target = Util.lookTarget(p, range);
        if (target == null) p.displayClientMessage(Component.literal("Нет цели"), true);
        return target instanceof Mob mob ? mob : null;
    }

    // R
    private static boolean gaze(ServerPlayer p) {
        int form = form(p);
        Util.sound(p, "dest_gaze", 1.5F, 1.1F - form * 0.08F);
        for (LivingEntity e : inSight(p, 12 + form * 6)) {
            Util.hurt(p, e, 6 + form * 5);
            Util.particles(p.serverLevel(), Util.dust(color(p), 2F), e.getBoundingBox().getCenter(), 30, 0.3, 0.5, 0.3, 0);
            Util.particles(p.serverLevel(), ParticleTypes.SQUID_INK, e.getBoundingBox().getCenter(), 8, 0.2, 0.4, 0.2, 0.05);
        }
        return true;
    }

    // Z: магический сон
    private static boolean sleep(ServerPlayer p) {
        LivingEntity t = Util.lookTarget(p, 32);
        if (t == null) {
            p.displayClientMessage(Component.literal("Нет цели"), true);
            return false;
        }
        Util.sound(t, "dest_sleep", 1.5F, 1.0F);
        if (isHoly(t)) {
            add(t, MobEffects.MOVEMENT_SLOWDOWN, 60, 2);
            add(t, MobEffects.WEAKNESS, 60, 1);
            p.causeFoodExhaustion(6F);
            p.displayClientMessage(Component.literal("Святая сила не даёт усыпить полностью"), true);
            return true;
        }
        ServerLevel level = p.serverLevel();
        Vec3 bed = t.position();
        float startHealth = t.getHealth();
        Tasks.add(p, 160 + form(p) * 40, age -> {
            // цель просыпается от урона
            if (!t.isAlive() || t.level() != level || t.getHealth() < startHealth) return false;
            t.teleportTo(bed.x, bed.y, bed.z);
            Util.push(t, Vec3.ZERO);
            add(t, MobEffects.MOVEMENT_SLOWDOWN, 20, 9);
            add(t, MobEffects.WEAKNESS, 20, 9);
            add(t, MobEffects.BLINDNESS, 30, 0);
            if (t instanceof Mob mob) {
                mob.setTarget(null);
                mob.getNavigation().stop();
            }
            if (age % 10 == 0) {
                Util.particles(level, ParticleTypes.WITCH, t.position().add(0, t.getBbHeight() + 0.3, 0), 6, 0.3, 0.2, 0.3, 0);
            }
            return true;
        });
        return true;
    }

    // X: разрушение заклинаний и чужих приказов
    private static boolean nullify(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Util.sound(p, "dest_nullify", 1.5F, 1.0F);
        List<MobEffect> bad = p.getActiveEffects().stream().map(MobEffectInstance::getEffect)
                .filter(e -> e.getCategory() == MobEffectCategory.HARMFUL).toList();
        bad.forEach(p::removeEffect);
        p.clearFire();
        for (Entity e : level.getEntitiesOfClass(Entity.class, p.getBoundingBox().inflate(16),
                e -> e instanceof Projectile || e instanceof PrimedTnt)) {
            Util.particles(level, Util.dust(color(p), 1.5F), e.position(), 12, 0.2, 0.2, 0.2, 0);
            e.discard();
        }
        for (LivingEntity e : inSight(p, 24)) {
            List<MobEffect> buffs = e.getActiveEffects().stream().map(MobEffectInstance::getEffect)
                    .filter(x -> x.getCategory() == MobEffectCategory.BENEFICIAL).toList();
            buffs.forEach(e::removeEffect);
            if (e instanceof Mob mob) mob.setTarget(null);
        }
        return true;
    }

    // C: поле разрушения (тратит сытость)
    private static boolean field(ServerPlayer p) {
        PlayerEyes.State s = PlayerEyes.state(p);
        s.destField = !s.destField;
        if (s.destField) Util.sound(p, "dest_field", 1.5F, 1.0F);
        p.displayClientMessage(Component.literal(s.destField ? "Поле разрушения" : "Поле выключено"), true);
        return true;
    }

    public static void fieldTick(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (!p.isCreative() && p.getFoodData().getFoodLevel() <= 4) {
            PlayerEyes.state(p).destField = false;
            p.displayClientMessage(Component.literal("Поле погасло: нет сил"), true);
            return;
        }
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(4),
                s -> s.getOwner() != p && s.getDeltaMovement().lengthSqr() > 0.01)) {
            Util.particles(level, Util.dust(color(p), 1.5F), shot.position(), 10, 0.15, 0.15, 0.15, 0);
            shot.discard();
        }
        for (int i = 0; i < 3; i++) {
            double a = p.tickCount * 0.25 + i * Math.PI * 2 / 3;
            Util.particles(level, Util.dust(i == 0 ? BLACK : color(p), 1.2F),
                    p.position().add(Math.cos(a) * 1.5, 0.2 + (p.tickCount % 20) * 0.08, Math.sin(a) * 1.5), 1, 0, 0, 0, 0);
        }
        if (p.tickCount % 20 == 0) {
            p.causeFoodExhaustion(1.5F);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 30, form(p) - 1, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 0, false, false));
            for (LivingEntity e : Util.around(p, p.position(), 4)) Util.hurt(p, e, 1 + form(p));
        }
    }

    // V: разрушение материи
    private static boolean matter(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int form = form(p);
        Vec3 from = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        Util.sound(p, "dest_matter", 2.0F, 1.0F);
        double radius = 0.8 + form * 0.6;
        Tasks.add(p, 10 + form * 4, age -> {
            Vec3 c = from.add(look.scale(3 + age * 1.5));
            int r = (int) Math.ceil(radius);
            BlockPos center = BlockPos.containing(c);
            if (!level.isLoaded(center)) return false;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
                if (Vec3.atCenterOf(pos).distanceTo(c) <= radius) Util.breakBlock(p, level, pos);
            }
            Util.particles(level, Util.dust(color(p), 2F), c, 20, radius / 2, radius / 2, radius / 2, 0);
            Util.particles(level, ParticleTypes.SMOKE, c, 10, radius / 2, radius / 2, radius / 2, 0.02);
            return true;
        });
        return true;
    }

    // J: разрушение оружия и брони
    private static boolean breakWeapon(ServerPlayer p) {
        LivingEntity t = Util.lookTarget(p, 24);
        if (t == null) {
            p.displayClientMessage(Component.literal("Нет цели"), true);
            return false;
        }
        Util.sound(t, "dest_break", 1.5F, 1.0F);
        List<EquipmentSlot> destroyed = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = t.getItemBySlot(slot);
            if (stack.isEmpty() || !stack.isDamageableItem()) continue;
            boolean legendary = stack.getItem() instanceof TieredItem tiered && tiered.getTier() == Tiers.NETHERITE
                    || stack.getItem() instanceof ArmorItem armor && armor.getMaterial() == ArmorMaterials.NETHERITE;
            if (legendary) {
                // сильнейшее снаряжение только сдерживается
                add(t, MobEffects.WEAKNESS, 200, 2);
                p.causeFoodExhaustion(8F);
                continue;
            }
            // у мобов вещь исчезает, игроку только снимает половину оставшейся прочности
            if (t instanceof Player) {
                int left = stack.getMaxDamage() - stack.getDamageValue();
                stack.setDamageValue(stack.getDamageValue() + left / 2);
            } else {
                destroyed.add(slot);
            }
        }
        destroyed.forEach(slot -> t.setItemSlot(slot, ItemStack.EMPTY));
        Util.particles(p.serverLevel(), ParticleTypes.CRIT, t.getBoundingBox().getCenter(), 40, 0.4, 0.7, 0.4, 0.3);
        return true;
    }

    // U: этого никогда не происходило
    private static boolean erase(ServerPlayer p) {
        Mob mob = nearestMob(p, 48);
        LivingEntity t = mob != null ? mob : Util.lookTarget(p, 48);
        if (t == null) return false;
        ServerLevel level = p.serverLevel();
        Util.sound(t, "dest_erase", 2.0F, 1.0F);
        Net.sendZoom(p);
        line(level, p.getEyePosition().add(0, -0.3, 0), t.getBoundingBox().getCenter(), color(p));
        if (isHoly(t)) {
            suppress(p, t, 25);
        } else if (t instanceof Player || t.getMaxHealth() > 100) {
            Util.hurt(p, t, 30);
        } else {
            Util.particles(level, ParticleTypes.REVERSE_PORTAL, t.getBoundingBox().getCenter(), 120, 0.4, 0.8, 0.4, 0.4);
            t.discard(); // без добычи и опыта: существа будто не было
        }
        return true;
    }

    // I: апокалипсис
    private static boolean apocalypse(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 c = Util.lookPoint(p, 64);
        Util.sound(p, "dest_apocalypse", 3.0F, 1.0F);
        Util.sound(level, c, "dest_apocalypse", 6.0F, 0.8F);
        Net.sendZoom(p);
        Tasks.add(p, 61, age -> {
            double r = 1 + age / 5.0;
            for (int i = 0; i < 90; i++) {
                // точки купола по спирали
                double y = i / 90.0;
                double ring = Math.sqrt(1 - y * y);
                double a = i * 2.399963 + age * 0.1;
                Util.particles(level, Util.dust(i % 4 == 0 ? BLACK : 0xFF5A20, 3F),
                        c.add(Math.cos(a) * ring * r, y * r, Math.sin(a) * ring * r), 1, 0, 0, 0, 0);
            }
            if (age == 60) {
                Util.particles(level, ParticleTypes.EXPLOSION_EMITTER, c, 6, 4, 2, 4, 0);
                Util.sound(level, c, "cube_fall", 6.0F, 0.7F);
                for (LivingEntity e : Util.around(p, c, 14)) {
                    if (isHoly(e)) suppress(p, e, 30);
                    else Util.hurt(p, e, 80);
                }
                BlockPos center = BlockPos.containing(c);
                for (BlockPos pos : BlockPos.betweenClosed(center.offset(-9, -5, -9), center.offset(9, 9, 9))) {
                    if (pos.distSqr(center) <= 81) Util.breakBlock(p, level, pos);
                }
            }
            return true;
        });
        return true;
    }
}
