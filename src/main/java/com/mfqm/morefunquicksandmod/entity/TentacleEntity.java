package com.mfqm.morefunquicksandmod.entity;

import com.mfqm.morefunquicksandmod.ModConfig;
import com.mfqm.morefunquicksandmod.gameplay.QuicksandPhysics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A destructible capture appendage tied to a pit and a single victim UUID. */
public final class TentacleEntity extends Entity {
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.FLOAT);
    private EntityReference<LivingEntity> target;
    private float health = 10;
    private int hurtDelay, age;
    private boolean retreating;
    public TentacleEntity(EntityType<? extends TentacleEntity> type, Level level) { super(type, level); setNoGravity(true); }
    public boolean isMud() { return BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath().equals("mud_tentacles"); }
    public void bind(LivingEntity victim) { target = EntityReference.of(victim); entityData.set(TARGET, victim.getId()); }
    public float extension() { return entityData.get(HEIGHT); }
    public LivingEntity victim() {
        if (level().isClientSide()) return level().getEntity(entityData.get(TARGET)) instanceof LivingEntity living ? living : null;
        return EntityReference.get(target, level(), LivingEntity.class);
    }
    public static boolean acceptsPit(String id, boolean mud) {
        return mud ? java.util.Set.of("mud", "jungle_quicksand", "soft_quicksand").contains(id) : id.equals("swallowing_flesh");
    }
    private boolean validPit() { return acceptsPit(QuicksandPhysics.id(level().getBlockState(blockPosition())), isMud()); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { builder.define(TARGET, -1); builder.define(HEIGHT, 0F); }
    @Override public void tick() {
        super.tick(); if (!(level() instanceof ServerLevel server)) return;
        if (hurtDelay > 0) --hurtDelay;
        LivingEntity victim = victim();
        boolean active = validPit() && health > 0 && victim != null && victim.isAlive() && !victim.isSpectator()
                && !victim.hasInfiniteMaterials() && victim.level() == level() && distanceToSqr(victim) < 16
                && (isMud() ? ModConfig.SERVER.mudTentacles.get() : ModConfig.SERVER.tentaclesInFlesh.get());
        long time=server.getGameTime();
        if (!active) retreating=true;
        if (!retreating) {
            double distance=Math.hypot(getX()-victim.getX(),getZ()-victim.getZ());
            double depth=blockPosition().getY()+1-victim.getY();
            // A target can move out during the wind-up. Check for competing grabs on the legacy clock.
            if (distance>=2 || depth < -1 || depth>=2 || distance>.75 && time%32==0) retreating=true;
            if (age<60 && time%32==0 && victim.hasEffect(MobEffects.WEAKNESS)
                    && victim.hasEffect(MobEffects.MINING_FATIGUE)
                    && victim.getEffect(MobEffects.MINING_FATIGUE).getAmplifier()>2) retreating=true;
        }
        if (retreating) {
            entityData.set(TARGET,-1);
            entityData.set(HEIGHT,Math.max(0,extension()-.12F));
            if (extension()<=0) discard();
            return;
        }
        age=Math.min(500,age+1);
        entityData.set(HEIGHT,Math.min(2F,age/30F));
        entityData.set(TARGET,victim.getId());
        Vec3 direction=new Vec3(getX()-victim.getX(),0,getZ()-victim.getZ());
        double reach=direction.length();
        if (reach>.75) return;
        double power=1+(age-60)/100.0;
        if (time%32==0) applyDebuffs(victim);
        if (age>60) {
            double divisor=Math.max(100/power,10);
            double delta=getY()-victim.getY();
            double vertical=-.01;
            if (Math.abs(delta)>.075) vertical+=-.05+delta/(divisor/4);
            Vec3 pull=direction.scale(reach>=.075 ? 2/divisor : 0).add(0,vertical,0);
            victim.setDeltaMovement(victim.getDeltaMovement().add(pull)); victim.hurtMarked=true;
            QuicksandPhysics.coat(victim,isMud() ? "mud" : "swallowing_flesh",5,600);
        }
        if (time%32==0 && isMud()) {
            BlockPos pos = blockPosition();
            var state = server.getBlockState(pos);
            for (var property : state.getProperties()) if (property.getName().equals("variant") && property instanceof net.minecraft.world.level.block.state.properties.IntegerProperty integer && integer.getPossibleValues().contains(3))
                server.setBlock(pos, state.setValue(integer, 3), 3);
        }
    }
    void applyDebuffs(LivingEntity victim) {
        if (age<60 || retreating) return;
        double power=1+(age-60)/100.0;
        victim.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE,100,(int)(power*16)+1,false,false));
        victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,100,(int)(power*4)+1,false,false));
    }
    @Override public boolean isPickable() { return health > 0; }
    @Override public boolean hurtServer(ServerLevel server, DamageSource source, float damage) {
        if (hurtDelay > 0 || isInvulnerableToBase(source)) return false;
        health -= damage; hurtDelay = 20; playSound(SoundEvents.SLIME_HURT, 0.5F, 0.5F); return true;
    }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("GrabAge",age); output.putBoolean("Retreating",retreating);
        EntityReference.store(target, output, "Target"); output.putFloat("Health", health); output.putFloat("Extension", extension());
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        age=Math.clamp(input.getIntOr("GrabAge",0),0,500); retreating=input.getBooleanOr("Retreating",false);
        target = input.read("Target", EntityReference.<LivingEntity>codec()).orElse(null);
        health = input.getFloatOr("Health", 10); entityData.set(HEIGHT, input.getFloatOr("Extension", 0));
    }
}
