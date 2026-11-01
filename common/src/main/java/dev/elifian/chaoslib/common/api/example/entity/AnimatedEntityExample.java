package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
//#if MC < 26.3
import net.minecraft.nbt.CompoundTag;
//#endif
//#if MC >= 26.3
//$$ import net.minecraft.world.level.storage.ValueInput;
//$$ import net.minecraft.world.level.storage.ValueOutput;
//#endif

/** Entity animated from an animation file: /summon chaoslib:example_animated_entity. */
public class AnimatedEntityExample extends PathfinderMob implements ChaosRetainedEntity {
    private static final EntityDataAccessor<Boolean> ACTIVE = SynchedEntityData.defineId(AnimatedEntityExample.class, EntityDataSerializers.BOOLEAN);

    public AnimatedEntityExample(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0d)
                .add(Attributes.MOVEMENT_SPEED, 0.2d)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0d);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.7d));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }


    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide()) this.setActive(!this.isActive());

//#if MC >= 26.3
        //$$ return InteractionResult.SUCCESS;
//#else
        return InteractionResult.sidedSuccess(this.level().isClientSide());
//#endif
    }

    public boolean isActive() {
        return this.entityData.get(ACTIVE);
    }

    public void setActive(boolean active) {
        this.entityData.set(ACTIVE, active);
    }

//#if MC >= 1.21.1
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder builder) {
        //$$ super.defineSynchedData(builder);
        //$$ builder.define(ACTIVE, false);
    //$$ }
//#else
    @Override
        protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ACTIVE, false);
    }
//#endif

//#if MC >= 26.3
    //$$ @Override
    //$$ public void readAdditionalSaveData(ValueInput input) {
        //$$ super.readAdditionalSaveData(input);
        //$$ this.setActive(input.getBooleanOr("Active", false));
    //$$ }
//$$
    //$$ @Override
    //$$ public void addAdditionalSaveData(ValueOutput output) {
        //$$ super.addAdditionalSaveData(output);
        //$$ output.putBoolean("Active", this.isActive());
    //$$ }
//#else
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setActive(tag.getBoolean("Active"));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Active", this.isActive());
    }
//#endif
}
