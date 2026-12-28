package com.qumara.mod.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** Fruta que lanza Qumara. Explota sin romper bloques y suelta un Pimpollo Floral. */
public class BombaEntity extends ThrowableProjectile implements Animated {
    public BombaEntity(EntityType<? extends BombaEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) { }

    @Override
    protected double getDefaultGravity() { return 0.05; }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity instanceof Player && super.canHitEntity(entity);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 4, 0.8, 0.4, 0.8, 0);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(),
                getSoundSource(), 1.5f, 1.3f);
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(2.5))) {
            p.hurt(damageSources().thrown(this, getOwner()), 7.0f);
        }
        discard();
    }
}
