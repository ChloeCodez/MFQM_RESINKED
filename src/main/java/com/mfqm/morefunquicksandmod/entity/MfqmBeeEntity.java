package com.mfqm.morefunquicksandmod.entity;

import com.mfqm.morefunquicksandmod.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Legacy hostile flying bee, independent from the vanilla pollination/hive lifecycle. */
public final class MfqmBeeEntity extends Monster {
    private Vec3 destination;
    private int flightDelay;
    private int stingDelay;
    public MfqmBeeEntity(EntityType<? extends MfqmBeeEntity> type, Level level) {
        super(type, level); setNoGravity(true); xpReward = 1;
    }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.ATTACK_DAMAGE, 1.25)
                .add(Attributes.FOLLOW_RANGE, 16).add(Attributes.MOVEMENT_SPEED, 0.3);
    }
    @Override protected void registerGoals() { targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true)); }
    @Override public void tick() {
        super.tick(); setNoGravity(true);
        if (!(level() instanceof ServerLevel server)) return;
        if (stingDelay > 0) --stingDelay;
        var target=getTarget();
        if (target!=null && target.isAlive() && distanceToSqr(target)<256 && hasLineOfSight(target)) {
            destination=target.position();
            if (distanceToSqr(target)<4 && getBoundingBox().intersects(target.getBoundingBox().inflate(.25))
                    && stingDelay==0) {
                Vec3 before=target.getDeltaMovement();
                if (doHurtTarget(server,target)) {
                    Vec3 change=target.getDeltaMovement().subtract(before);
                    target.setDeltaMovement(before.add(change.scale(.25)));
                    setDeltaMovement(getDeltaMovement().subtract(change.scale(.5)));
                    target.invulnerableTime/=2;
                }
                stingDelay=20;
            }
        } else if (destination==null || position().distanceToSqr(destination)<1 ||
                position().distanceToSqr(destination)>1800 || horizontalCollision) {
            destination=position().add(random.nextDouble()*8-4,random.nextDouble()*8-4,random.nextDouble()*8-4);
        }
        if (--flightDelay<=0) {
            flightDelay=2+random.nextInt(2);
            Vec3 path=destination.subtract(position());
            Vec3 step=path.normalize();
            for (int n=1;n<path.length();n++) {
                if (!server.noCollision(this,getBoundingBox().move(step.scale(n)))) {
                    destination=null;
                    return;
                }
            }
            setDeltaMovement(getDeltaMovement().add(step.scale(.1)));
            setYRot((float)(-Math.atan2(step.x,step.z)*180/Math.PI)); yBodyRot=getYRot();
        }
    }
    @Override protected double getDefaultGravity() { return 0; }
    @Override protected SoundEvent getAmbientSound() { return ModSounds.BEE_SAY.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.BEE_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.BEE_HURT.get(); }
}
