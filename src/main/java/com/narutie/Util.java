package com.narutie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Util {
    private Util() {}

    public static final String PUPPET_TAG = "narutie_puppet";
    private static final int RESTORE_LIMIT = 30000;

    private record Spot(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim, BlockPos pos) {}

    private static final Map<UUID, LinkedHashMap<Spot, BlockState>> BROKEN = new HashMap<>();

    public static Vector3f rgb(int c) {
        return new Vector3f((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F);
    }

    public static DustParticleOptions dust(int color, float size) {
        return new DustParticleOptions(rgb(color), size);
    }

    /** Частицы, видимые издалека. */
    public static void particles(ServerLevel level, ParticleOptions type, Vec3 p, int count,
                                 double dx, double dy, double dz, double speed) {
        for (ServerPlayer viewer : level.players()) {
            level.sendParticles(viewer, type, true, p.x, p.y, p.z, count, dx, dy, dz, speed);
        }
    }

    public static void sound(Entity at, String name, float volume, float pitch) {
        sound((ServerLevel) at.level(), at.position(), name, volume, pitch);
    }

    public static void sound(ServerLevel level, Vec3 p, String name, float volume, float pitch) {
        level.playSound(null, p.x, p.y, p.z, Narutie.sound(name), SoundSource.PLAYERS, volume, pitch);
    }

    public static boolean isEnemy(ServerPlayer owner, Entity e) {
        if (!(e instanceof LivingEntity living) || e == owner || !living.isAlive() || e.isSpectator()) return false;
        if (e.getTags().contains(PUPPET_TAG)) return false;
        if (e instanceof OwnableEntity pet && owner.getUUID().equals(pet.getOwnerUUID())) return false;
        if (e instanceof Player other) return !other.isCreative() && owner.canHarmPlayer(other);
        return true;
    }

    public static List<LivingEntity> around(ServerPlayer owner, Vec3 center, double radius) {
        AABB box = new AABB(center, center).inflate(radius);
        return owner.serverLevel().getEntitiesOfClass(LivingEntity.class, box,
                e -> isEnemy(owner, e) && e.position().distanceToSqr(center) <= radius * radius);
    }

    /** Ближайший враг на линии взгляда (не сквозь стены). */
    public static LivingEntity lookTarget(ServerPlayer p, double range) {
        Vec3 from = p.getEyePosition();
        Vec3 to = lookPoint(p, range);
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(from, to).inflate(1.5), x -> isEnemy(p, x))) {
            var hit = e.getBoundingBox().inflate(0.6).clip(from, to);
            if (hit.isPresent() && from.distanceToSqr(hit.get()) < bestDist) {
                bestDist = from.distanceToSqr(hit.get());
                best = e;
            }
        }
        return best;
    }

    /** Точка, куда смотрит игрок: блок или конец луча. */
    public static Vec3 lookPoint(ServerPlayer p, double range) {
        HitResult hit = p.pick(range, 1.0F, false);
        return hit.getLocation();
    }

    public static void hurt(ServerPlayer owner, LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        target.hurt(owner.damageSources().indirectMagic(owner, owner), amount);
    }

    public static void push(Entity e, Vec3 velocity) {
        e.setDeltaMovement(velocity);
        e.hurtMarked = true;
    }

    public static boolean canBreak(ServerPlayer owner, ServerLevel level, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || !level.mayInteract(owner, pos)) return false;
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && state.getDestroySpeed(level, pos) >= 0;
    }

    /** Ломает блок и запоминает его для восстановления. */
    public static void breakBlock(ServerPlayer owner, ServerLevel level, BlockPos pos) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || !level.mayInteract(owner, pos)) return;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                || state.getDestroySpeed(level, pos) < 0) return;
        LinkedHashMap<Spot, BlockState> map = BROKEN.computeIfAbsent(owner.getUUID(), id -> new LinkedHashMap<>());
        if (map.size() >= RESTORE_LIMIT) return;
        map.putIfAbsent(new Spot(level.dimension(), pos.immutable()), state);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
    }

    public static int restore(ServerPlayer owner) {
        LinkedHashMap<Spot, BlockState> map = BROKEN.remove(owner.getUUID());
        if (map == null) return 0;
        int count = 0;
        for (var entry : map.entrySet()) {
            ServerLevel level = owner.server.getLevel(entry.getKey().dim());
            if (level != null && level.getBlockState(entry.getKey().pos()).isAir()) {
                level.setBlock(entry.getKey().pos(), entry.getValue(), 18);
                count++;
            }
        }
        return count;
    }

    public static void clearAll() {
        BROKEN.clear();
    }
}
