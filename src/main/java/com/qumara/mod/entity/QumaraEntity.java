package com.qumara.mod.entity;

import com.qumara.mod.Qumara;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

public class QumaraEntity extends Monster implements Animated {
    public static final int INTRO = 0, IDLE = 1, SWEEP = 2, THROW = 3, SUMMON = 4;
    public static final int INTRO_TICKS = 280;
    public static final int SWEEP_HIT = 30;
    public static final float SWEEP_RADIUS = 7.0f;

    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(QumaraEntity.class, EntityDataSerializers.INT);

    public int stateTicks;
    private int cooldown = 40;
    private int turn;
    private int budTimer = 0;
    private int phase;
    private boolean locked;
    private UUID budId;
    private final ServerBossEvent bar = new ServerBossEvent(
            Component.translatable("entity.qumara.qumara"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);

    public QumaraEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 200;
        setPersistenceRequired();
        bar.setVisible(false); // se usa la barra propia (BossHud)
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 300.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, INTRO);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key) && level().isClientSide) stateTicks = 0;
    }

    public int state() { return entityData.get(STATE); }

    private void setState(int state) {
        entityData.set(STATE, state);
        stateTicks = 0;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        stateTicks++;
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        if (level().isClientSide || !isAlive()) return;
        ServerLevel level = (ServerLevel) level();
        bar.setProgress(getHealth() / getMaxHealth());

        List<Player> players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(32),
                p -> p.isAlive() && EntitySelector.NO_SPECTATORS.test(p));
        Player target = null;
        for (Player p : players) {
            if (target == null || distanceToSqr(p) < distanceToSqr(target)) target = p;
        }
        if (target != null && state() != SWEEP) face(target);

        switch (state()) {
            case INTRO -> {
                if (stateTicks == 60 || stateTicks == 200) playSound(SoundEvents.RAVAGER_ROAR, 3.0f, 0.6f);
                if (stateTicks % 10 == 0) {
                    level.sendParticles(ParticleTypes.CRIMSON_SPORE, getX(), getY() + 3, getZ(), 60, 3, 2, 3, 0);
                }
                if (stateTicks >= INTRO_TICKS) {
                    setState(IDLE);
                    spawnBulbs(level);
                    for (Player p : players) p.displayClientMessage(Component.translatable("qumara.aviso"), false);
                }
            }
            case IDLE -> {
                if (target != null && --cooldown <= 0) chooseAttack(target);
            }
            case SWEEP -> {
                if (stateTicks == SWEEP_HIT) sweep(level);
                if (stateTicks >= 50) rest();
            }
            case THROW -> {
                if (stateTicks == 14 && target != null) throwBombs(level, target);
                if (stateTicks >= 30) rest();
            }
            case SUMMON -> {
                if (stateTicks == 20) summon(level);
                if (stateTicks >= 30) rest();
            }
            default -> setState(IDLE);
        }
        if (tickCount % 10 == 0) {
            for (BulbaEntity b : level.getEntitiesOfClass(BulbaEntity.class, getBoundingBox().inflate(24))) b.setClosed(locked);
        }
        if (locked) tickBud(level);
    }

    private void face(Player target) {
        float yaw = (float) (Math.atan2(target.getZ() - getZ(), target.getX() - getX()) * 180.0 / Math.PI) - 90.0f;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void chooseAttack(Player target) {
        if (distanceTo(target) <= SWEEP_RADIUS && turn % 2 == 0) {
            setState(SWEEP);
        } else if (turn % 3 == 2) {
            setState(SUMMON);
            playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2.0f, 0.8f);
        } else {
            setState(THROW);
        }
        turn++;
    }

    private void rest() {
        setState(IDLE);
        cooldown = getHealth() < getMaxHealth() / 2 ? 25 : 45;
    }

    private void sweep(ServerLevel level) {
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3.0f, 0.6f);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    getX() + Math.cos(a) * 5, getY() + 1, getZ() + Math.sin(a) * 5, 1, 0, 0, 0, 0);
        }
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(SWEEP_RADIUS))) {
            double dx = p.getX() - getX();
            double dz = p.getZ() - getZ();
            if (dx * dx + dz * dz <= SWEEP_RADIUS * SWEEP_RADIUS && Math.abs(p.getY() - getY()) < 3) {
                if (p.hurt(damageSources().mobAttack(this), 12.0f)) {
                    p.knockback(1.8, -dx, -dz);
                    p.hurtMarked = true;
                }
            }
        }
    }

    private void throwBombs(ServerLevel level, Player target) {
        playSound(SoundEvents.WITCH_THROW, 3.0f, 0.6f);
        int count = getHealth() < getMaxHealth() / 2 ? 3 : 2;
        for (int i = 0; i < count; i++) {
            BombaEntity bomb = new BombaEntity(Qumara.BOMBA, level);
            bomb.setPos(getX(), getY() + 5.0, getZ());
            bomb.setOwner(this);
            double dx = target.getX() - getX() + (i == 0 ? 0 : random.nextGaussian() * 3);
            double dz = target.getZ() - getZ() + (i == 0 ? 0 : random.nextGaussian() * 3);
            double dy = target.getY() - bomb.getY();
            // Parabola que cae sobre el objetivo en 25 ticks (gravedad 0.05)
            double t = 25.0;
            bomb.setDeltaMovement(dx / t, dy / t + 0.025 * t, dz / t);
            level.addFreshEntity(bomb);
        }
    }

    private void summon(ServerLevel level) {
        int alive = level.getEntitiesOfClass(AzaleaEntity.class, getBoundingBox().inflate(24)).size();
        for (int i = 0; i < 3 && alive + i < 6; i++) {
            AzaleaEntity zombie = Qumara.AZALEA.create(level);
            if (zombie == null) return;
            double a = random.nextDouble() * Math.PI * 2;
            double x = getX() + Math.cos(a) * 5;
            double z = getZ() + Math.sin(a) * 5;
            zombie.moveTo(x, groundY(level, x, z), z, random.nextFloat() * 360, 0);
            level.addFreshEntity(zombie);
            level.sendParticles(ParticleTypes.CRIMSON_SPORE, x, zombie.getY() + 1, z, 30, 0.4, 0.8, 0.4, 0);
        }
    }

    /** Busca suelo cerca de la altura del boss (funciona tambien dentro de cuevas). */
    private double groundY(ServerLevel level, double x, double z) {
        for (int dy = 3; dy >= -4; dy--) {
            var pos = net.minecraft.core.BlockPos.containing(x, getY() + dy, z);
            if (level.getBlockState(pos).isAir() && !level.getBlockState(pos.below()).isAir()) return pos.getY();
        }
        return getY();
    }

    private void tickBud(ServerLevel level) {
        Entity bud = budId == null ? null : level.getEntity(budId);
        if (bud != null && bud.isAlive()) return;
        if (--budTimer > 0) return;
        PimpolloEntity fresh = Qumara.PIMPOLLO.create(level);
        if (fresh == null) return;
        double a = random.nextDouble() * Math.PI * 2;
        double x = getX() + Math.cos(a) * 10;
        double z = getZ() + Math.sin(a) * 10;
        fresh.moveTo(x, groundY(level, x, z), z, 0, 0);
        fresh.setBoss(getUUID());
        level.addFreshEntity(fresh);
        budId = fresh.getUUID();
        budTimer = 40;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (state() == INTRO && !source.is(DamageTypes.GENERIC_KILL)) return false;
        if (source.is(DamageTypes.GENERIC_KILL) || phase >= 3) return super.hurt(source, amount);
        if (locked) return false;
        // La vida no baja del siguiente nudo hasta reventar el Pimpollo Grande
        float floor = getMaxHealth() * (3 - phase) / 4f;
        boolean done = super.hurt(source, Math.min(amount, Math.max(0.1f, getHealth() - floor)));
        if (done && getHealth() <= floor + 0.5f) {
            setHealth(floor);
            locked = true;
            budTimer = 0;
            playSound(SoundEvents.RAVAGER_ROAR, 3.0f, 0.5f);
        }
        return done;
    }

    public void passPhase() {
        if (!locked) return;
        locked = false;
        phase++;
        budId = null;
    }

    private void spawnBulbs(ServerLevel level) {
        if (!level.getEntitiesOfClass(BulbaEntity.class, getBoundingBox().inflate(24)).isEmpty()) return;
        for (int side = -1; side <= 1; side += 2) {
            BulbaEntity bulb = Qumara.BULBA.create(level);
            if (bulb == null) return;
            double x = getX() + side * 9;
            bulb.moveTo(x, groundY(level, x, getZ()), getZ(), 0, 0);
            level.addFreshEntity(bulb);
        }
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= 52 && !level().isClientSide && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        bar.setProgress(0);
        if (level() instanceof ServerLevel level && budId != null) {
            Entity bud = level.getEntity(budId);
            if (bud != null) bud.discard();
        }
        if (level() instanceof ServerLevel level) {
            level.getEntitiesOfClass(BulbaEntity.class, getBoundingBox().inflate(24)).forEach(Entity::discard);
        }
    }

    @Override
    public String animName() {
        if (isDeadOrDying()) return "death";
        return switch (state()) {
            case INTRO -> "intro";
            case SWEEP -> stateTicks >= 18 && stateTicks < 48 ? "attack" : "idle";
            case THROW, SUMMON -> "attack";
            default -> "idle";
        };
    }

    @Override
    public float animSeconds(float partialTick) {
        if (isDeadOrDying()) return (deathTime + partialTick) / 20f;
        int ticks = state() == SWEEP && animName().equals("attack") ? stateTicks - 18 : stateTicks;
        return (ticks + partialTick) / 20f;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IntroDone", state() != INTRO);
        if (budId != null) tag.putUUID("Bud", budId);
        tag.putInt("Phase", phase);
        tag.putBoolean("Locked", locked);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("IntroDone")) entityData.set(STATE, IDLE);
        phase = tag.getInt("Phase");
        locked = tag.getBoolean("Locked");
        if (tag.hasUUID("Bud")) budId = tag.getUUID("Bud");
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }
}
