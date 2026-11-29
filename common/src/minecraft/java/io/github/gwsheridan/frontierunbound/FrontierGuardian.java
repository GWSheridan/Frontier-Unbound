package io.github.gwsheridan.frontierunbound;

import io.github.gwsheridan.frontierunbound.progression.GuardianBalance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

public final class FrontierGuardian extends Monster {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(FrontierServer.MOD_ID, "frontier_guardian");
    private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, ID);
    private static final EntityDataAccessor<Boolean> CHARGING =
        SynchedEntityData.defineId(FrontierGuardian.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FRACTURED =
        SynchedEntityData.defineId(FrontierGuardian.class, EntityDataSerializers.BOOLEAN);

    private int cooldown = 60;
    private int charge;

    private FrontierGuardian(EntityType<? extends FrontierGuardian> type, Level level) {
        super(type, level);
    }

    public static EntityType<FrontierGuardian> createType() {
        return EntityType.Builder.of(FrontierGuardian::new, MobCategory.MONSTER)
            .sized(2.35f, 3.2f).eyeHeight(2.8f).clientTrackingRange(10)
            .fireImmune().noSave().noSummon().build(KEY);
    }

    @SuppressWarnings("unchecked")
    public static EntityType<FrontierGuardian> type() {
        return (EntityType<FrontierGuardian>) BuiltInRegistries.ENTITY_TYPE.getOrThrow(KEY).value();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 96)
            .add(Attributes.ATTACK_DAMAGE, 7)
            .add(Attributes.MOVEMENT_SPEED, .23)
            .add(Attributes.FOLLOW_RANGE, 34)
            .add(Attributes.KNOCKBACK_RESISTANCE, .8)
            .add(Attributes.ARMOR, 4);
    }

    void prepare(GuardianBalance plan) {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(plan.health());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(plan.attack());
        setHealth(plan.health());
        setPersistenceRequired();
        setCanPickUpLoot(false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHARGING, false);
        builder.define(FRACTURED, false);
    }

    public boolean charging() {
        return entityData.get(CHARGING);
    }

    public boolean fractured() {
        return entityData.get(FRACTURED);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.05, true) {
            @Override
            public boolean canUse() {
                return !charging() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !charging() && super.canContinueToUse();
            }
        });
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        var encounter = encounter(level);
        if (encounter == null || !encounter.controls(this)) {
            discard();
            return;
        }
        if (!fractured() && getHealth() <= getMaxHealth() * .5f) {
            entityData.set(FRACTURED, true);
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.29);
            cooldown = Math.min(cooldown, 25);
            playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6f, .65f);
        }
        double radius = fractured() ? 6 : 4.5;
        if (charge > 0) {
            getNavigation().stop();
            if (--charge == 0) {
                entityData.set(CHARGING, false);
                ring(level, radius, true);
                playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.8f, .57f);
                pulse(level, encounter, radius);
                cooldown = fractured() ? 45 : 74;
            } else if (charge % 4 == 0) {
                ring(level, radius, false);
            }
        } else if (cooldown > 0) {
            cooldown--;
        } else if (getTarget() != null && distanceToSqr(getTarget()) <= 144 && onGround()) {
            charge = fractured() ? 20 : 28;
            entityData.set(CHARGING, true);
            getNavigation().stop();
            ring(level, radius, false);
            playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.6f, .65f);
        }
    }

    private void ring(ServerLevel level, double radius, boolean impact) {
        var particle = impact ? ParticleTypes.END_ROD : ParticleTypes.SOUL_FIRE_FLAME;
        int points = impact ? 32 : 24;
        for (int index = 0; index < points; index++) {
            double angle = 2 * Math.PI * index / points;
            level.sendParticles(particle, getX() + radius * Math.cos(angle), getY() + .16,
                getZ() + radius * Math.sin(angle), impact ? 3 : 1, .09, .03, .09, impact ? .16 : 0);
        }
    }

    private void pulse(ServerLevel level, GuardianEncounter encounter, double radius) {
        var damage = damageSources().mobAttack(this);
        float strength = fractured() ? 10 : 7;
        for (var defender : encounter.defenders()) {
            double dx = defender.getX() - getX();
            double dz = defender.getZ() - getZ();
            if (dx * dx + dz * dz <= radius * radius && Math.abs(defender.getY() - getY()) <= 2
                && defender.hurtServer(level, damage, strength)) {
                defender.knockback(.85, -dx, -dz, damage, strength);
            }
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        var encounter = encounter(level);
        return encounter != null && encounter.controls(this) && encounter.isDefender(target)
            && !charging() && super.doHurtTarget(level, target);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        var encounter = encounter(level);
        return encounter != null && encounter.controls(this) && encounter.isDefender(source.getEntity())
            && super.hurtServer(level, source, amount);
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        // The encounter awards the shared Frontier reward once per world.
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public boolean dampensVibrations() {
        return true;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    private static GuardianEncounter encounter(ServerLevel level) {
        var frontier = FrontierServer.get(level.getServer());
        return frontier == null ? null : frontier.guardian();
    }
}
