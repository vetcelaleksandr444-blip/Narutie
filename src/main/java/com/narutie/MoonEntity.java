package com.narutie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Падающая луна пробуждённого Тенсейгана. */
public class MoonEntity extends Entity {
    /** Диаметр: в 3 раза больше обычного удара (около 7 блоков). */
    public static final float SIZE = 21.0F;
    private static final EntityDataAccessor<Float> TARGET_Y =
            SynchedEntityData.defineId(MoonEntity.class, EntityDataSerializers.FLOAT);

    private ServerPlayer owner;
    private double speed;

    public MoonEntity(EntityType<? extends MoonEntity> type, Level level) {
        super(type, level);
    }

    public void setup(ServerPlayer owner, double targetY) {
        this.owner = owner;
        entityData.set(TARGET_Y, (float) targetY);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(TARGET_Y, 0.0F);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(SIZE, SIZE);
    }

    @Override
    public void tick() {
        super.tick();
        boolean server = !level().isClientSide;
        if (server && (owner == null || owner.hasDisconnected() || owner.level() != level() || tickCount > 400)) {
            discard();
            return;
        }
        // падение считается и на клиенте, чтобы движение было плавным
        double stop = entityData.get(TARGET_Y) - 4;
        speed = Math.min(speed + 0.02, 0.9);
        setPos(getX(), Math.max(stop, getY() - speed), getZ());
        if (!server) return;

        ServerLevel level = (ServerLevel) level();
        if (tickCount % 4 == 0) {
            Util.particles(level, ParticleTypes.FLAME, position(), 40, SIZE / 3, 1, SIZE / 3, 0.02);
            Util.particles(level, ParticleTypes.LARGE_SMOKE, position().add(0, SIZE, 0), 30, SIZE / 3, 2, SIZE / 3, 0.02);
        }
        if (tickCount % 30 == 0) Util.sound(level, owner.position(), "meteor", 2.0F, 0.5F);
        if (getY() <= stop) {
            impact(level);
            discard();
        }
    }

    private void impact(ServerLevel level) {
        Vec3 ground = new Vec3(getX(), entityData.get(TARGET_Y), getZ());
        Util.sound(level, ground, "cube_fall", 8.0F, 0.6F);
        Util.sound(level, ground, "impact", 8.0F, 0.5F);
        Util.sound(level, owner.position(), "impact", 2.0F, 0.6F);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            double r = i % 2 == 0 ? 7 : 14;
            Util.particles(level, ParticleTypes.EXPLOSION_EMITTER,
                    ground.add(Math.cos(a) * r, 1, Math.sin(a) * r), 1, 0, 0, 0, 0);
        }
        for (LivingEntity e : Util.around(owner, ground, 24)) {
            Util.hurt(owner, e, 100);
            Util.push(e, e.position().subtract(ground).normalize().scale(2.5).add(0, 1, 0));
        }
        // кратер: эллипсоид радиусом 11 и глубиной 7
        BlockPos center = BlockPos.containing(ground.x, ground.y - 1, ground.z);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-11, -7, -11), center.offset(11, 5, 11))) {
            double x = (pos.getX() - center.getX()) / 11.0;
            double y = (pos.getY() - center.getY()) / 7.0;
            double z = (pos.getZ() - center.getZ()) / 11.0;
            if (x * x + y * y + z * z <= 1) Util.breakBlock(owner, level, pos);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
