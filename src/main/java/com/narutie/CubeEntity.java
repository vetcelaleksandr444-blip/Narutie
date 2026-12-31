package com.narutie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Гигантский чёрный куб Дайкокутена. */
public class CubeEntity extends Entity {
    private static final EntityDataAccessor<Float> SIZE =
            SynchedEntityData.defineId(CubeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> LANDED =
            SynchedEntityData.defineId(CubeEntity.class, EntityDataSerializers.BOOLEAN);

    private ServerPlayer owner;
    private float damage;
    private double speed;
    private int landedTicks;

    public CubeEntity(EntityType<? extends CubeEntity> type, Level level) {
        super(type, level);
    }

    public void setup(ServerPlayer owner, float size, float damage) {
        this.owner = owner;
        this.damage = damage;
        entityData.set(SIZE, size);
    }

    public float size() {
        return entityData.get(SIZE);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(SIZE, 2.0F);
        entityData.define(LANDED, false);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(size(), size());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (SIZE.equals(key)) refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    @Override
    public void tick() {
        super.tick();
        boolean server = !level().isClientSide;
        if (server && (owner == null || owner.hasDisconnected() || owner.level() != level()
                || getY() < level().getMinBuildHeight())) {
            discard();
            return;
        }
        if (!entityData.get(LANDED)) {
            fall(server);
        } else if (server) {
            suppress();
        }
    }

    // падение считается и на клиенте, чтобы движение было плавным
    private void fall(boolean server) {
        speed = Math.min(speed + 0.06, 1.6);
        double move = 0;
        while (move < speed && level().noCollision(this, getBoundingBox().move(0, -(move + 0.2), 0))) {
            move += 0.2;
        }
        setPos(getX(), getY() - move, getZ());
        if (server && move < speed) {
            entityData.set(LANDED, true);
            impact();
        }
    }

    private void impact() {
        ServerLevel level = (ServerLevel) level();
        float size = size();
        Vec3 base = position();
        Util.sound(level, base, "cube_fall", 4.0F, 1.0F);
        Util.particles(level, ParticleTypes.EXPLOSION_EMITTER, base, 1, 0, 0, 0, 0);
        Util.particles(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, base.add(0, 0.5, 0), 40,
                size / 2, 0.3, size / 2, 0.03);
        for (LivingEntity e : Util.around(owner, base, size + 2)) Util.hurt(owner, e, damage);
        int r = (int) Math.ceil(size / 2);
        BlockPos center = BlockPos.containing(base.x, base.y - 0.5, base.z);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -1, -r), center.offset(r, 0, r))) {
            Util.breakBlock(owner, level, pos);
        }
    }

    /** Зона подавления: слепота, тяжесть, цель теряется. */
    private void suppress() {
        landedTicks++;
        if (landedTicks % 10 == 0) {
            for (LivingEntity e : Util.around(owner, position(), size() + 4)) {
                e.removeEffect(MobEffects.GLOWING);
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3));
                if (e instanceof Mob mob) mob.setTarget(null);
            }
        }
        if (landedTicks >= 80) {
            Util.particles((ServerLevel) level(), ParticleTypes.LARGE_SMOKE, position().add(0, size() / 2, 0), 60,
                    size() / 3, size() / 3, size() / 3, 0.02);
            discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
