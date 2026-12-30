package com.mfqm.morefunquicksandmod.entity;

import com.mfqm.morefunquicksandmod.ModConfig;
import com.mfqm.morefunquicksandmod.gameplay.QuicksandPhysics;
import com.mfqm.morefunquicksandmod.registry.ModEntities;
import com.mfqm.morefunquicksandmod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** The four legacy blobs share geometry but retain separate capture, combat and habitat rules. */
public final class BlobEntity extends Monster {
    private static final EntityDataAccessor<Float> DEPTH = SynchedEntityData.defineId(BlobEntity.class, EntityDataSerializers.FLOAT);
    private final java.util.List<ItemStack> stolenItems = new java.util.ArrayList<>();
    private int jumpDelay = 10 + random.nextInt(20);
    private float targetDepth;
    private int pullDelay;
    private int attackDelay;
    private int splitDelay;
    private boolean releasing;
    public float squish;
    public float oldSquish;
    private boolean wasGrounded;

    public enum Kind {
        VORE("sinking_slime", 20, 2, 45, 0.015F, 1F, 5, 4, 10, .75F),
        MUD("mire", 25, 2, 35, 0.015F, 1F, 10, 5, 20, .8F),
        SAND("soft_quicksand", 15, 1, 20, 0.020F, 0.75F, 0, 3, 100, .85F),
        TAR("tar", 30, 3, 55, 0.015F, 1F, 20, 6, 30, .9F);
        public final String coating;
        public final double health, damage;
        public final int pullTicks, effect, divisor, idleDelay;
        public final float sink, pulse, decay;
        Kind(String coating, double health, double damage, int pullTicks, float sink, float pulse, int effect, int divisor, int idleDelay, float decay) {
            this.divisor=divisor; this.idleDelay=idleDelay; this.decay=decay;
            this.coating = coating; this.health = health; this.damage = damage;
            this.pullTicks = pullTicks; this.sink = sink; this.pulse = pulse; this.effect = effect;
        }
    }

    public BlobEntity(EntityType<? extends BlobEntity> type, Level level) { super(type, level); this.xpReward = 3; }
    public Kind kind() {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath();
        return switch (id) { case "muddy_blob" -> Kind.MUD; case "sand_blob" -> Kind.SAND; case "tar_slime" -> Kind.TAR; default -> Kind.VORE; };
    }
    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, kind.health)
                .add(Attributes.ATTACK_DAMAGE, kind.damage).add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FOLLOW_RANGE, 16).add(Attributes.KNOCKBACK_RESISTANCE, 0.7);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(DEPTH, 0F); }
    public float swallowDepth() { return entityData.get(DEPTH); }
    private void setDepth(float value) { entityData.set(DEPTH, Mth.clamp(value, 0, 14)); }
    @Override public void tick() {
        oldSquish = squish;
        super.tick();
        squish *= kind().decay;
        if (onGround() != wasGrounded) squish = onGround() ? -0.5F : 1F;
        wasGrounded = onGround();
        if (!(level() instanceof ServerLevel server)) return;
        if (splitDelay > 0) --splitDelay;
        if (attackDelay > 0) --attackDelay;
        Kind kind = kind();
        if (kind == Kind.SAND && (isInWater() || server.isRainingAt(blockPosition())))
            hurtServer(server, damageSources().drown(), 10);
        if (!isAlive()) return;
        if (getFirstPassenger() instanceof LivingEntity victim) {
            var input=QuicksandPhysics.state(victim);
            long age=server.getGameTime()-input.inputTick;
            boolean sneak=victim.isShiftKeyDown() || (input.sneakInput && age>=0 && age<5);
            if (victim.level()!=server || !victim.isAlive()
                    || victim.isSpectator() || victim.hasInfiniteMaterials()) {
                releasePassenger(victim);
                return;
            }
            applyCaptureEffects(victim,kind);
            if (swallowDepth()<12.5F) {
                targetDepth+=kind.sink;
                // Legacy pullTime starts at zero and tests before decrement.
                if (pullDelay--<=0) {
                    pullDelay=kind.pullTicks+random.nextInt(10);
                    targetDepth+=kind.pulse;
                    squish=1.5F;
                    playSound(SoundEvents.MAGMA_CUBE_JUMP,.25F,.25F+(random.nextFloat()-random.nextFloat())*.4F);
                }
            } else if (server.getGameTime()%(kind==Kind.TAR ? 2 : 4)==0 && random.nextInt(5)==0) {
                damageCaptive(server,victim);
            }
            // Apply the port's struggle to the same target as the classic pulls.
            // Visible depth lags behind, especially during the first pull.
            if (sneak) {
                targetDepth=Math.max(0, targetDepth-.06F);
                if (targetDepth==0) {
                    releasePassenger(victim);
                    return;
                }
            }
            approachDepth();
            if (kind!=Kind.SAND) QuicksandPhysics.coat(victim,kind.coating,
                    Mth.clamp((int)(swallowDepth()*.8F),1,10),kind==Kind.VORE ? 500 : 1000);
            setDeltaMovement(getDeltaMovement().multiply(.2,1,.2));
        } else {
            targetDepth=Math.max(0,targetDepth-.5F);
            approachDepth();
            LivingEntity target = getTarget();
            if (onGround() && jumpDelay--<=0) {
                jumpDelay=kind.idleDelay+random.nextInt(kind==Kind.SAND ? 40 : 20);
                if (target!=null) jumpDelay/=kind==Kind.SAND ? 10 : 3;
                Vec3 direction = target == null ? new Vec3(random.nextDouble()-0.5, 0, random.nextDouble()-0.5) : target.position().subtract(position());
                direction = new Vec3(direction.x, 0, direction.z).normalize();
                setDeltaMovement(direction.scale(0.24).add(0, 0.42, 0));
                if (target != null) getLookControl().setLookAt(target, 30, 30);
                playSound(SoundEvents.SLIME_JUMP, 0.5F, 0.7F);
            }
            if (target instanceof Player player && attackDelay==0 && isEffectiveAi()
                    && getBoundingBox().inflate(.15).intersects(player.getBoundingBox())) tryCapture(server,player);
        }
    }

    float targetDepth() { return targetDepth; }
    int pullDelay() { return pullDelay; }
    private void approachDepth() {
        float gap=targetDepth-swallowDepth();
        if (Math.abs(gap)>.1F) setDepth(swallowDepth()+gap*.1F);
        else if (targetDepth==0) setDepth(0);
    }

    void tryCapture(ServerLevel server,Player player) {
        Kind kind=kind();
        if (isVehicle() || !player.isAlive() || player.hasInfiniteMaterials() || player.isSpectator()
                || player.isPassenger() || !hasLineOfSight(player)
                || distanceToSqr(player)>=(kind==Kind.TAR ? 6.75 : 6)) return;
        float scale=Math.max(1,player.getMaxHealth()/20);
        boolean vulnerable=player.getHealth()<(kind==Kind.VORE ? 8 : 10)*scale;
        if (!vulnerable && !doHurtTarget(server,player)) return;
        if (vulnerable && random.nextInt(10)==0) doHurtTarget(server,player);
        if (!player.isAlive()) return;
        int bound=Math.max(1,(int)(player.getHealth()/scale/kind.divisor));
        if (!player.isShiftKeyDown() && !isEyeInFluid(net.minecraft.tags.FluidTags.WATER) && random.nextInt(bound)==0
                && player.startRiding(this,true,true)) {
            targetDepth=random.nextInt(kind==Kind.VORE ? 10 : 5)==0 ? (kind==Kind.TAR ? 3 : 2) : 0;
            setDepth(0);
            pullDelay=0;
        }
        if (kind==Kind.MUD) slow(player,100,0);
        if (kind==Kind.TAR) { slow(player,50,5); weaken(player,100,2); }
        if (kind!=Kind.SAND) QuicksandPhysics.coat(player,kind.coating,1,kind==Kind.VORE ? 500 : 1000);
    }

    private static void slow(LivingEntity victim,int duration,int amplifier) {
        victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,duration,amplifier,false,false));
    }
    private static void weaken(LivingEntity victim,int duration,int amplifier) {
        victim.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE,duration,amplifier,false,false));
        victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,duration,amplifier,false,false));
    }
    private static void applyCaptureEffects(LivingEntity victim,Kind kind) {
        if (kind==Kind.SAND) return;
        weaken(victim,100,kind.effect);
        if (kind==Kind.MUD) slow(victim,100,0);
        if (kind==Kind.TAR) {
            // Vanilla keeps the longer, weaker effect behind the strong one.
            weaken(victim,200,3);
            slow(victim,200,3);
        }
    }

    void damageCaptive(ServerLevel server,LivingEntity victim) {
        float hp=victim.getHealth();
        float amount=(float)(victim.getMaxHealth()*.1*ModConfig.SERVER.damageMultiplier.get());
        if (kind()==Kind.SAND) {
            victim.hurtServer(server,damageSources().inWall(),amount);
            if (victim.getHealth()<=hp) victim.hurtServer(server,damageSources().generic(),amount);
        } else victim.hurtServer(server,damageSources().drown(),amount);
    }
    // Vanilla draws hunger only when the vehicle has no visible hearts.
    @Override public boolean showVehicleHealth() { return false; }
    @Override public boolean shouldRiderSit() { return false; }
    @Override protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        move.accept(passenger, getX(), getY() + getBbHeight() * 0.75 - Math.min(1.5625, swallowDepth() * 0.125), getZ());
    }
    @Override protected boolean canAddPassenger(Entity passenger) { return getPassengers().isEmpty() && passenger instanceof Player; }
    public boolean preventsDismount() { return isAlive() && !releasing && (targetDepth>0 || swallowDepth()>0); }
    public void rescuePassenger(Entity victim, double strength) {
        if (victim.getVehicle() != this) return;
        float pull=(float)Math.max(.05,strength*8);
        targetDepth=Math.max(0,targetDepth-pull);
        setDepth(swallowDepth()-pull);
        if (swallowDepth() <= 0) releasePassenger(victim);
    }
    public void releasePassenger(Entity victim) {
        releasing = true;
        try { victim.stopRiding(); } finally { releasing = false; }
        targetDepth=0;
        pullDelay=0;
        attackDelay=20;
        setDepth(0);
        victim.setDeltaMovement(victim.getDeltaMovement().add(0, 0.25, 0));
        victim.hurtMarked = true;
    }
    private static boolean protectedWeapon(ServerLevel server, Player player) {
        var registry=server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        for (var key : java.util.List.of(net.minecraft.world.item.enchantment.Enchantments.KNOCKBACK,
                net.minecraft.world.item.enchantment.Enchantments.SHARPNESS))
            if (player.getMainHandItem().getEnchantmentLevel(registry.getOrThrow(key))>0) return true;
        return false;
    }

    @Override public boolean hurtServer(ServerLevel server, DamageSource source, float damage) {
        Kind kind = kind();
        Player theftTarget = null;
        ItemStack theftStack = ItemStack.EMPTY;
        ItemStack theftSnapshot = ItemStack.EMPTY;
        if (kind == Kind.TAR && source.is(DamageTypeTags.IS_FIRE)) { damage *= 2; igniteForSeconds(10); }
        if ((kind == Kind.MUD || kind == Kind.TAR) && server.getDifficulty() == Difficulty.HARD
                && source.getEntity() instanceof Player player && source.getDirectEntity() == player
                && !player.hasInfiniteMaterials() && !protectedWeapon(server,player) && damage < 3F * Math.max(1,getMaxHealth()/(float)kind.health) && damage < getHealth()
                && stolenItems.size() < 5 && (player.getMainHandItem().is(ItemTags.MELEE_WEAPON_ENCHANTABLE) || player.getMainHandItem().is(ItemTags.MINING_ENCHANTABLE))) {
            theftTarget = player; theftStack = player.getMainHandItem(); theftSnapshot = theftStack.copy();
        }
        if (kind == Kind.SAND) {
            damage=Math.max(damage*.2F,1);
            if (source.is(DamageTypeTags.IS_FIRE)) damage*=.5F;
            if (!isVehicle() && splitDelay == 0 && source.getDirectEntity() instanceof Player attacker
                    && attacker.isAlive() && attacker.moveDist>0 && random.nextInt(5)==0 && getHealth()>damage) {
                BlobEntity split = ModEntities.SAND_BLOB.get().create(server, EntitySpawnReason.TRIGGERED);
                if (split!=null) split.setPos(position());
                if (split!=null && server.addFreshEntity(split)) {
                    splitDelay=split.splitDelay=200;
                    setHealth(getMaxHealth());
                    var impulse=new Vec3(random.nextDouble()*.5-.25,random.nextDouble()*.25+.25,random.nextDouble()*.5-.25);
                    setDeltaMovement(impulse); split.setDeltaMovement(impulse.multiply(-1,1,-1));
                    squish=split.squish=2;
                    return true;
                }
            }
        }
        boolean result = super.hurtServer(server, source, damage);
        // Damage hooks and invulnerability may reject a hit or change its held item.
        // Transfer only the exact equipment that qualified for an accepted, nonlethal hit.
        if (result && isAlive() && theftTarget != null && stolenItems.size() < 5
                && theftTarget.getMainHandItem() == theftStack && ItemStack.matches(theftStack, theftSnapshot)) {
            stolenItems.add(theftSnapshot); theftTarget.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            setPersistenceRequired();
            if (kind==Kind.TAR) { slow(theftTarget,100,5); weaken(theftTarget,100,10); }
            else slow(theftTarget,100,0);
            playSound(SoundEvents.SLIME_ATTACK, 0.5F, 0.6F);
        }
        if (result && isAlive() && (kind==Kind.MUD || kind==Kind.TAR) && server.getDifficulty()==Difficulty.HARD
                && source.getDirectEntity() instanceof Player attacker && !attacker.hasInfiniteMaterials()
                && !protectedWeapon(server,attacker)
                && (theftTarget==attacker || attacker.getMainHandItem().is(ItemTags.MELEE_WEAPON_ENCHANTABLE)
                    || attacker.getMainHandItem().is(ItemTags.MINING_ENCHANTABLE))) {
            for (var effect : java.util.List.of(MobEffects.MINING_FATIGUE,MobEffects.WEAKNESS)) {
                var old=attacker.getEffect(effect);
                int amp=old==null ? -1 : old.getAmplifier();
                attacker.addEffect(new MobEffectInstance(effect,100+Math.max(0,amp*20),
                        Math.min(amp+(kind==Kind.TAR ? 4 : 1),kind==Kind.TAR ? 10 : 5),false,false));
            }
        }
        if (result && kind==Kind.TAR && source.getDirectEntity() instanceof Player attacker
                && !attacker.hasInfiniteMaterials() && theftTarget==null
                && !attacker.getMainHandItem().is(ItemTags.MELEE_WEAPON_ENCHANTABLE)
                && !attacker.getMainHandItem().is(ItemTags.MINING_ENCHANTABLE)) {
            slow(attacker,200,5); weaken(attacker,200,10);
        }
        if (result && !isAlive())
            for (Entity passenger : java.util.List.copyOf(getPassengers())) releasePassenger(passenger);
        return result;
    }
    @Override protected void dropCustomDeathLoot(ServerLevel server, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(server, source, recentlyHit);
        int looting = source.getEntity() instanceof LivingEntity attacker
                ? net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentLevel(server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.LOOTING), attacker) : 0;
        if (kind() == Kind.SAND) {
            dropCount(server, Items.SLIME_BALL, Math.max(0, (random.nextInt(2) + random.nextInt(1 + looting)) * 2 - 2));
            dropCount(server, ModItems.byId("soft_quicksand"), Math.max(0, random.nextInt(2) + random.nextInt(1 + looting) - 1));
            dropCount(server, Items.SAND, Math.max(0, (random.nextInt(2) + random.nextInt(1 + looting)) * 3 - 1));
        } else {
            dropCount(server, Items.SLIME_BALL, (kind() == Kind.VORE ? 8 : 4) + random.nextInt(8) + random.nextInt(1 + looting));
            if (kind() == Kind.MUD) dropCount(server, ModItems.byId("peat_item"), random.nextInt(2) + random.nextInt(1 + looting));
            if (kind() == Kind.TAR) dropCount(server, Items.COAL, 1 + random.nextInt(4) + random.nextInt(1 + looting));
        }
    }
    @Override protected void dropEquipment(ServerLevel server) {
        super.dropEquipment(server);
        returnStolenItems(server);
    }
    @Override public void remove(RemovalReason reason) {
        // Unloading and dimension transfer preserve the saved inventory. Destructive
        // removal (including peaceful despawn) must return player property once.
        if (!isRemoved() && reason.shouldDestroy() && level() instanceof ServerLevel server) returnStolenItems(server);
        super.remove(reason);
    }
    private void returnStolenItems(ServerLevel server) {
        if (stolenItems.isEmpty()) return;
        var items = java.util.List.copyOf(stolenItems);
        stolenItems.clear();
        for (ItemStack stack : items) spawnAtLocation(server, stack);
    }
    private void dropCount(ServerLevel level, net.minecraft.world.item.Item item, int amount) { if (amount > 0) spawnAtLocation(level, new ItemStack(item, amount)); }
    @Override public boolean removeWhenFarAway(double distance) { return stolenItems.isEmpty() && getPassengers().isEmpty(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SLIME_DEATH; }
    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output); output.putFloat("SwallowDepth", swallowDepth());
        output.putFloat("CaptureTarget",targetDepth); output.putInt("PullDelay",pullDelay); output.putInt("SplitCooldown", splitDelay);
        var list = output.list("StolenItems", ItemStack.CODEC); stolenItems.forEach(list::add);
    }
    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input); setDepth(input.getFloatOr("SwallowDepth", 0));
        targetDepth=Mth.clamp(input.getFloatOr("CaptureTarget",swallowDepth()),0,16);
        pullDelay=Mth.clamp(input.getIntOr("PullDelay",0),0,64); splitDelay = Math.max(0, input.getIntOr("SplitCooldown", 0));
        stolenItems.clear(); for (ItemStack stack : input.listOrEmpty("StolenItems", ItemStack.CODEC)) if (stolenItems.size() < 5 && !stack.isEmpty()) stolenItems.add(stack);
        if (!stolenItems.isEmpty()) setPersistenceRequired();
    }
    public static boolean canSpawn(EntityType<BlobEntity> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        boolean configured = ModConfig.SERVER_SPEC.isLoaded();
        if (level.getDifficulty() == Difficulty.PEACEFUL || (configured && !ModConfig.SERVER.enableCustomSlimes.get())) return false;
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        boolean enabled = !configured || switch (id) { case "muddy_blob" -> ModConfig.SERVER.spawnMuddyBlob.get(); case "sand_blob" -> ModConfig.SERVER.spawnSandBlob.get(); case "tar_slime" -> ModConfig.SERVER.spawnTarSlime.get(); default -> ModConfig.SERVER.spawnVoreSlime.get(); };
        if (!enabled) return false;
        if (id.equals("vore_slime")) return pos.getY() < level.getSeaLevel() - 12 && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
        if (id.equals("tar_slime")) {
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3,-2,-3), pos.offset(3,1,3)))
                if (level.hasChunkAt(near) && BuiltInRegistries.BLOCK.getKey(level.getBlockState(near).getBlock()).getPath().equals("tar")) return true;
            return false;
        }
        return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random);
    }
}
