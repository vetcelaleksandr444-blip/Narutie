package com.narutie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@Mod.EventBusSubscriber(modid = Narutie.ID)
public final class Kokugan {
    private Kokugan() {}

    private static final int YELLOW = 0xFFD21E, BLACK = 0x0A0A0A, RED = 0x9B1030;
    private static final int POCKET_LIMIT = 8;
    private static final int KILLS_PER_STAGE = 5;

    public static boolean use(ServerPlayer p, int slot) {
        return switch (slot) {
            case 0 -> compress(p);
            case 1 -> micro(p);
            case 2 -> rods(p);
            case 3 -> cubes(p);
            case 4 -> release(p);
            case 5 -> nextStage(p);
            default -> false;
        };
    }

    // ---- стадии колеса Дхармы ----

    public static int stage(ServerPlayer p) {
        return Math.max(1, PlayerEyes.data(p).getInt("narutieStage"));
    }

    public static int maxStage(ServerPlayer p) {
        return Math.max(1, PlayerEyes.data(p).getInt("narutieMaxStage"));
    }

    public static void setStage(ServerPlayer p, int stage) {
        PlayerEyes.data(p).putInt("narutieMaxStage", Math.max(stage, maxStage(p)));
        PlayerEyes.data(p).putInt("narutieStage", stage);
        Util.sound(p, "wheel_click", 1.5F, 0.8F + stage * 0.07F);
        wheel(p.serverLevel(), p.position().add(0, 0.2, 0), 1.0 + stage * 0.15, stage);
        p.displayClientMessage(Component.literal("Колесо Дхармы: стадия " + stage), true);
        PlayerEyes.sync(p);
    }

    private static boolean nextStage(ServerPlayer p) {
        int max = maxStage(p);
        if (max == 1) {
            p.displayClientMessage(Component.literal("Новые сегменты открываются убийствами: по "
                    + KILLS_PER_STAGE + " на стадию"), true);
            return false;
        }
        setStage(p, stage(p) % max + 1);
        return true;
    }

    /** Колесо из частиц: чёрный обод и спицы, жёлтые сегменты по числу стадий. */
    private static void wheel(ServerLevel level, Vec3 c, double r, int segments) {
        for (int i = 0; i < 40; i++) {
            double a = Math.PI * 2 * i / 40;
            Util.particles(level, Util.dust(BLACK, 1.2F), c.add(Math.cos(a) * r, 0, Math.sin(a) * r), 1, 0, 0, 0, 0);
        }
        for (int s = 0; s < 8; s++) {
            double a = Math.PI * 2 * s / 8;
            for (double d = 0.2; d < r; d += 0.2) {
                Util.particles(level, Util.dust(BLACK, 0.8F), c.add(Math.cos(a) * d, 0, Math.sin(a) * d), 1, 0, 0, 0, 0);
            }
            if (s < segments) {
                Util.particles(level, Util.dust(YELLOW, 2.0F),
                        c.add(Math.cos(a) * r * 1.2, 0, Math.sin(a) * r * 1.2), 3, 0.05, 0.05, 0.05, 0);
            }
        }
    }

    // ---- пассивные эффекты ----

    public static void tick(ServerPlayer p) {
        if (p.tickCount % 10 != 0) return;
        add(p, MobEffects.DIG_SPEED, 40, (stage(p) - 1) / 3); // скорость атаки
        if (Micro.is(p)) {
            add(p, MobEffects.MOVEMENT_SPEED, 40, 3);
            add(p, MobEffects.JUMP, 40, 3);
            add(p, MobEffects.SLOW_FALLING, 40, 0);
            for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24),
                    m -> m.getTarget() == p)) {
                mob.setTarget(null);
            }
        }
    }

    private static void add(LivingEntity e, MobEffect effect, int time, int level) {
        e.addEffect(new MobEffectInstance(effect, time, level, false, false));
    }

    /** Повышенная реакция: уклонение от атак. */
    @SubscribeEvent
    public static void dodge(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !PlayerEyes.isOn(p)
                || PlayerEyes.current(p) != Eye.KOKUGAN) return;
        if (Micro.is(p) && event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
            event.setCanceled(true);
        } else if (event.getSource().getEntity() != null && event.getSource().getEntity() != p
                && p.getRandom().nextFloat() < 0.05F + 0.02F * stage(p)) {
            event.setCanceled(true);
            Util.particles(p.serverLevel(), Util.dust(YELLOW, 1.2F), p.position().add(0, 1, 0), 12, 0.4, 0.6, 0.4, 0);
            p.displayClientMessage(Component.literal("Уклонение!"), true);
        }
    }

    @SubscribeEvent
    public static void kill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || !(event.getEntity() instanceof Mob)
                || !PlayerEyes.isOn(p) || PlayerEyes.current(p) != Eye.KOKUGAN) return;
        CompoundTag data = PlayerEyes.data(p);
        int kills = data.getInt("narutieKills") + 1;
        data.putInt("narutieKills", kills);
        if (kills % KILLS_PER_STAGE == 0 && maxStage(p) < 8) {
            setStage(p, maxStage(p) + 1);
            Net.sendActivate(p, Eye.KOKUGAN);
        }
    }

    // ---- Сукунахикона: сжатие ----

    private static ListTag pocket(ServerPlayer p) {
        CompoundTag data = PlayerEyes.data(p);
        if (!data.contains("narutiePocket")) data.put("narutiePocket", new ListTag());
        return data.getList("narutiePocket", Tag.TAG_COMPOUND);
    }

    public static int pocketSize(ServerPlayer p) {
        return PlayerEyes.data(p).getList("narutiePocket", Tag.TAG_COMPOUND).size();
    }

    private static boolean compress(ServerPlayer p) {
        ListTag pocket = pocket(p);
        if (pocket.size() >= POCKET_LIMIT) {
            p.displayClientMessage(Component.literal("Карман полон: выпусти что-нибудь (V)"), true);
            return false;
        }
        ServerLevel level = p.serverLevel();
        double range = 20 + stage(p) * 3;
        Vec3 from = p.getEyePosition();
        Vec3 to = Util.lookPoint(p, range);
        Vec3 look = p.getLookAngle();

        Entity best = null;
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(from, to).inflate(3),
                e -> e instanceof Projectile || e instanceof FallingBlockEntity)) {
            Vec3 offset = e.position().subtract(from);
            boolean close = offset.length() < 6 && offset.normalize().dot(look) > 0.5;
            boolean aimed = e.getBoundingBox().inflate(1.5).clip(from, to).isPresent();
            if ((close || aimed) && (best == null || e.distanceToSqr(p) < best.distanceToSqr(p))) best = e;
        }

        CompoundTag stored = new CompoundTag();
        Vec3 point;
        if (best instanceof FallingBlockEntity falling) {
            stored.put("block", NbtUtils.writeBlockState(falling.getBlockState()));
            point = falling.position();
            falling.discard();
        } else if (best != null) {
            CompoundTag entity = new CompoundTag();
            if (!best.saveAsPassenger(entity)) return false;
            stored.put("entity", entity);
            stored.putDouble("speed", best.getDeltaMovement().length());
            point = best.getBoundingBox().getCenter();
            best.discard();
        } else {
            HitResult hit = p.pick(range, 1.0F, false);
            if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
                p.displayClientMessage(Component.literal("Нечего сжимать"), true);
                return false;
            }
            BlockPos pos = block.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (!Util.canBreak(p, level, pos) || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                p.displayClientMessage(Component.literal("Это не сжать"), true);
                return false;
            }
            stored.put("block", NbtUtils.writeBlockState(state));
            point = Vec3.atCenterOf(pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        pocket.add(stored);
        Net.sendZoom(p);
        Util.sound(level, point, "compress", 1.5F, 1.0F);
        Util.sound(p, "compress", 0.7F, 1.0F);
        compressEffect(level, point, look);
        return true;
    }

    /** Жёлто-чёрное кольцо, которое стягивается в точку. */
    private static void compressEffect(ServerLevel level, Vec3 c, Vec3 look) {
        Vec3 a = look.cross(new Vec3(0, 1, 0));
        Vec3 side = a.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : a.normalize();
        Vec3 up = side.cross(look).normalize();
        Tasks.add(age -> {
            double r = 1.4 * (1 - age / 8.0);
            for (int i = 0; i < 20; i++) {
                double t = Math.PI * 2 * i / 20 + age * 0.4;
                Util.particles(level, Util.dust(i % 2 == 0 ? YELLOW : BLACK, 1.0F),
                        c.add(side.scale(Math.cos(t) * r)).add(up.scale(Math.sin(t) * r)), 1, 0, 0, 0, 0);
            }
            if (age < 7) return true;
            Util.particles(level, ParticleTypes.END_ROD, c, 4, 0, 0, 0, 0.02);
            return false;
        });
    }

    // ---- возврат из кармана ----

    private static boolean release(ServerPlayer p) {
        ListTag pocket = pocket(p);
        if (pocket.isEmpty()) {
            p.displayClientMessage(Component.literal("Карман пуст"), true);
            return false;
        }
        ServerLevel level = p.serverLevel();
        CompoundTag stored = pocket.getCompound(pocket.size() - 1);
        Vec3 look = p.getLookAngle();
        Vec3 start = p.getEyePosition().add(look.scale(1.5));

        if (stored.contains("block")) {
            BlockPos pos = BlockPos.containing(start);
            if (!level.isEmptyBlock(pos)) {
                p.displayClientMessage(Component.literal("Нет места перед тобой"), true);
                return false;
            }
            BlockState state = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), stored.getCompound("block"));
            FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, state);
            Util.push(falling, look.scale(1.6));
            var done = new HashSet<LivingEntity>();
            Tasks.add(p, 100, age -> {
                if (falling.isRemoved()) return false;
                for (LivingEntity e : Util.around(p, falling.position(), 2)) {
                    if (done.add(e)) Util.hurt(p, e, 14);
                }
                return true;
            });
        } else {
            CompoundTag tag = stored.getCompound("entity").copy();
            tag.remove("UUID");
            tag.remove("inGround");
            tag.remove("inBlockState");
            Entity entity = EntityType.create(tag, level).orElse(null);
            if (entity == null) {
                pocket.remove(pocket.size() - 1);
                return false;
            }
            double speed = Math.max(stored.getDouble("speed"), 1.2);
            entity.setPos(start.x, start.y, start.z);
            if (entity instanceof Projectile projectile) projectile.setOwner(p);
            if (entity instanceof AbstractHurtingProjectile fire) {
                fire.xPower = look.x * 0.1;
                fire.yPower = look.y * 0.1;
                fire.zPower = look.z * 0.1;
            }
            Util.push(entity, look.scale(speed));
            level.addFreshEntity(entity);
        }
        pocket.remove(pocket.size() - 1);
        Util.sound(p, "release", 1.5F, 1.0F);
        Util.particles(level, ParticleTypes.CLOUD, start, 15, 0.2, 0.2, 0.2, 0.15);
        return true;
    }

    // ---- микро-форма ----

    private static boolean micro(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (!Micro.is(p)) {
            Util.sound(p, "micro_in", 1.0F, 1.0F);
            wheel(level, p.position().add(0, 1, 0), 1.2, stage(p));
            Micro.set(p, true);
            return true;
        }
        if (!fits(p, p.position())) {
            p.displayClientMessage(Component.literal("Слишком тесно, чтобы вернуться"), true);
            return false;
        }
        LivingEntity target = Util.around(p, p.position(), 5).stream().findFirst().orElse(null);
        Micro.set(p, false);
        Util.sound(p, "micro_out", 1.5F, 1.0F);
        if (target != null) {
            Vec3 facing = Vec3.directionFromRotation(0, target.getYRot());
            Vec3 behind = target.position().subtract(facing.scale(target.getBbWidth() / 2 + 0.9));
            if (fits(p, behind)) {
                p.connection.teleport(behind.x, behind.y, behind.z, target.getYRot(), 10);
                Util.hurt(p, target, 14 + stage(p) * 2);
                Util.particles(level, ParticleTypes.CRIT, target.getBoundingBox().getCenter(), 30, 0.3, 0.5, 0.3, 0.3);
            }
        }
        Util.particles(level, ParticleTypes.CLOUD, p.position().add(0, 0.1, 0), 40, 0.8, 0.05, 0.8, 0.12);
        return true;
    }

    private static boolean fits(ServerPlayer p, Vec3 at) {
        return p.serverLevel().noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(at).deflate(0.001));
    }

    // ---- чёрные штыри ----

    private static boolean rods(ServerPlayer p) {
        int stage = stage(p);
        LivingEntity main = Util.lookTarget(p, 24 + stage * 4);
        if (main == null) {
            p.displayClientMessage(Component.literal("Нет цели"), true);
            return false;
        }
        ServerLevel level = p.serverLevel();
        List<LivingEntity> targets = new ArrayList<>();
        targets.add(main);
        if (stage >= 4) {
            for (LivingEntity e : Util.around(p, main.position(), 4)) {
                if (e != main) targets.add(e);
            }
        }
        List<Vec3> holds = targets.stream().map(Entity::position).toList();
        Util.sound(main, "rods", 1.5F, 1.0F);
        Tasks.add(p, 36 + stage * 6, age -> {
            for (int i = 0; i < targets.size(); i++) {
                LivingEntity t = targets.get(i);
                if (!t.isAlive() || t.level() != level) continue;
                Vec3 c = holds.get(i).add(0, t.getBbHeight() / 2, 0);
                if (age < 6) {
                    Util.particles(level, Util.dust(BLACK, 0.7F), c, 8, 1.0, 0.8, 1.0, 0);
                    continue;
                }
                if (age == 6) {
                    Util.hurt(p, t, 8 + stage);
                    t.stopUsingItem();
                    if (t instanceof Mob mob) {
                        mob.setTarget(null);
                        mob.getNavigation().stop();
                    }
                }
                t.teleportTo(holds.get(i).x, holds.get(i).y, holds.get(i).z);
                Util.push(t, Vec3.ZERO);
                add(t, MobEffects.MOVEMENT_SLOWDOWN, 20, 6);
                if (age % 3 == 0) {
                    for (int rod = 0; rod < 5; rod++) {
                        double a = Math.PI * 2 * rod / 5;
                        Vec3 outer = c.add(Math.cos(a) * 1.3, 1.1, Math.sin(a) * 1.3);
                        Vec3 d = c.subtract(outer);
                        for (int k = 0; k <= 8; k++) {
                            Util.particles(level, Util.dust(k == 0 ? RED : BLACK, k == 0 ? 1.4F : 0.8F),
                                    outer.add(d.scale(k / 8.0)), 1, 0, 0, 0, 0);
                        }
                    }
                }
            }
            return true;
        });
        return true;
    }

    // ---- гигантские кубы ----

    private static boolean cubes(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int stage = stage(p);
        Vec3 target = Util.lookPoint(p, 48 + stage * 5);
        int count = Math.min(5, 1 + stage / 2);
        float size = 2.0F + stage * 0.4F;
        double height = Math.min(target.y + 22, level.getMaxBuildHeight() - size);
        Vec3 sky = new Vec3(target.x, height + size + 1, target.z);
        Util.sound(p, "cube_summon", 2.0F, 1.0F);
        Util.sound(level, target, "cube_summon", 3.0F, 0.8F);
        wheel(level, sky, 5, stage);
        Tasks.add(p, 16, age -> {
            if (age == 15) {
                for (int i = 0; i < count; i++) {
                    double a = Math.PI * 2 * i / Math.max(1, count - 1);
                    double r = i == 0 ? 0 : size * 1.3;
                    CubeEntity cube = Narutie.CUBE.get().create(level);
                    if (cube == null) continue;
                    cube.setup(p, size, 20 + stage * 4);
                    cube.setPos(target.x + Math.cos(a) * r, height, target.z + Math.sin(a) * r);
                    level.addFreshEntity(cube);
                }
            }
            return true;
        });
        return true;
    }
}
