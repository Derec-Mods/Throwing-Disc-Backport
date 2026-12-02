package io.github.derexxd.throwing_disc.entity;

import io.github.derexxd.throwing_disc.item.ModItems;
import io.github.derexxd.throwing_disc.item.ThrowingDiscTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class ThrowingDiscEntity extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Boolean> ID_RETURNING = SynchedEntityData.defineId(ThrowingDiscEntity.class, EntityDataSerializers.BOOLEAN);
    private static final Set<ThrowingDiscEntity> ACTIVE_DISCS = new HashSet<>();
    private ThrowingDiscTier tier = ThrowingDiscTier.IRON;
    private InteractionHand thrownHand = InteractionHand.MAIN_HAND;
    private UUID ownerUUID;
    private int flightTicks = 0;
    private int bounces = 0;
    private boolean dispensed = false;
    private final Set<UUID> hitEntities = new HashSet<>();

    public ThrowingDiscEntity(EntityType<? extends ThrowableItemProjectile> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(true);
    }

    public ThrowingDiscEntity(Level level, double x, double y, double z, ItemStack stack, ThrowingDiscTier tier) {
        super(ModEntities.THROWING_DISC, level);
        this.setPos(x, y, z);
        ItemStack singleStack = stack.copy();
        singleStack.setCount(1);
        this.setItem(singleStack);
        this.tier = tier;
        this.setNoGravity(true);
        this.dispensed = true;
    }

    public ThrowingDiscEntity(Level level, LivingEntity shooter, ItemStack stack, ThrowingDiscTier tier, InteractionHand hand) {
        super(ModEntities.THROWING_DISC, shooter, level);
        ItemStack singleStack = stack.copy();
        singleStack.setCount(1);
        this.setItem(singleStack);
        this.tier = tier;
        this.thrownHand = hand;
        this.ownerUUID = shooter.getUUID();
        this.setNoGravity(true);
        if (!level.isClientSide()) {
            ACTIVE_DISCS.add(this);
        }
    }

    @Override
    public ItemStack getItem() {
        ItemStack item = super.getItem();
        if (item.getCount() != 1) {
            ItemStack copy = item.copy();
            copy.setCount(1);
            return copy;
        }
        return item;
    }

    public ThrowingDiscTier getTier() {
        return this.tier;
    }

    public InteractionHand getThrownHand() {
        return this.thrownHand;
    }

    public boolean isReturning() {
        return this.entityData.get(ID_RETURNING);
    }

    public void setReturning(boolean returning) {
        this.entityData.set(ID_RETURNING, returning);
        if (returning) {
            this.hitEntities.clear();
            this.noPhysics = true;
        }
    }

    public boolean isDispensed() {
        return this.dispensed;
    }

    public void setDispensed(boolean dispensed) {
        this.dispensed = dispensed;
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.IRON_THROWING_DISC;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ID_RETURNING, false);
    }

    @Override
    public void tick() {
        this.baseTick();
        this.flightTicks++;

        if (isReturning()) {
            this.noPhysics = true;

            if (!level().isClientSide()) {
                if (this.ownerUUID != null) {
                    ACTIVE_DISCS.add(this);
                }
                Entity owner = getOwner();

                if (this.flightTicks > 240) {
                    recoverOrDrop(owner);
                    discard();
                    return;
                }

                if (owner instanceof Player player && owner.isAlive()) {
                    Vec3 target = owner.getEyePosition().subtract(0.0, 0.2, 0.0);
                    Vec3 dir = target.subtract(position());

                    if (dir.length() < 1.3) {
                        if (!player.getAbilities().instabuild) {
                            ItemStack returnStack = getItem();
                            if (player.getItemInHand(this.thrownHand).isEmpty()) {
                                player.setItemInHand(this.thrownHand, returnStack);
                            } else if (!player.getInventory().add(returnStack)) {
                                player.drop(returnStack, false);
                            }
                        }
                        level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 0.6F, 1.0F);
                        discard();
                        return;
                    }

                    Vec3 desiredVelocity = dir.normalize().scale(Math.min(1.2, 0.5 + (this.flightTicks * 0.02)));
                    setDeltaMovement(getDeltaMovement().lerp(desiredVelocity, 0.28));
                } else {
                    spawnAtLocation(getItem());
                    discard();
                    return;
                }
            }

            Vec3 start = position();
            Vec3 motion = getDeltaMovement();
            Vec3 end = start.add(motion);

            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    level(),
                    this,
                    start,
                    end,
                    getBoundingBox().expandTowards(motion).inflate(1.0),
                    this::canHitEntity
            );

            if (entityHit != null) {
                onHitEntity(entityHit);
            }

            setPos(end.x, end.y, end.z);
            return;
        }

        if (!level().isClientSide()) {
            if (this.dispensed) {
                if (this.flightTicks >= 25) {
                    dropAsItem();
                    return;
                }
            } else {
                if (this.ownerUUID != null) {
                    ACTIVE_DISCS.add(this);
                }
                if (this.flightTicks > 240) {
                    recoverOrDrop(getOwner());
                    discard();
                    return;
                }
                if (this.flightTicks >= 25) {
                    setReturning(true);
                    return;
                }
            }
        }

        Vec3 start = position();
        Vec3 motion = getDeltaMovement();
        Vec3 end = start.add(motion);

        BlockHitResult blockHit = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 rayLimit = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : end;

        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level(),
                this,
                start,
                rayLimit,
                getBoundingBox().expandTowards(motion).inflate(1.0),
                this::canHitEntity
        );

        if (entityHit != null) {
            onHitEntity(entityHit);
        }

        if (blockHit.getType() != HitResult.Type.MISS) {
            onHitBlock(blockHit);
        } else {
            setPos(end.x, end.y, end.z);
            checkInsideBlocks();
        }
    }

    private void recoverOrDrop(Entity owner) {
        if (owner instanceof Player player && owner.isAlive()) {
            if (!player.getAbilities().instabuild) {
                ItemStack returnStack = getItem();
                if (player.getItemInHand(this.thrownHand).isEmpty()) {
                    player.setItemInHand(this.thrownHand, returnStack);
                } else if (!player.getInventory().add(returnStack)) {
                    player.drop(returnStack, false);
                }
            }
        } else {
            spawnAtLocation(getItem());
        }
    }

    private void dropAsItem() {
        if (!level().isClientSide()) {
            ItemStack stack = getItem().copy();
            if (stack.isDamageableItem()) {
                int newDamage = stack.getDamageValue() + 1;
                if (newDamage < stack.getMaxDamage()) {
                    stack.setDamageValue(newDamage);
                    spawnAtLocation(stack);
                } else {
                    playSound(SoundEvents.ITEM_BREAK, 0.8F, 0.8F + level().random.nextFloat() * 0.4F);
                }
            } else {
                spawnAtLocation(stack);
            }
        }
        discard();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity.isSpectator() || !entity.isAlive() || !entity.isPickable()) {
            return false;
        }
        Entity owner = getOwner();
        if (entity == owner) {
            return false;
        }
        return !this.hitEntities.contains(entity.getUUID());
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        Entity target = hitResult.getEntity();
        if (target == getOwner() || this.hitEntities.contains(target.getUUID())) {
            return;
        }

        this.hitEntities.add(target.getUUID());
        Entity owner = getOwner();
        DamageSource damageSource = damageSources().thrown(this, owner);
        target.hurt(damageSource, this.tier.getDamage());
        playSound(SoundEvents.TRIDENT_HIT, 1.0F, 1.0F);
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 12, 0.25, 0.25, 0.25, 0.15);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hitResult) {
        if (isReturning()) {
            return;
        }

        BlockPos pos = hitResult.getBlockPos();
        BlockState state = level().getBlockState(pos);
        state.onProjectileHit(level(), state, hitResult, this);

        if (state.is(Blocks.DECORATED_POT)) {
            level().destroyBlock(pos, true, this);
            Vec3 end = position().add(getDeltaMovement());
            setPos(end.x, end.y, end.z);
            return;
        }

        Direction face = hitResult.getDirection();
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        Vec3 motion = getDeltaMovement();

        double dot = motion.dot(normal);
        if (dot < 0.0) {
            Vec3 reflected = motion.subtract(normal.scale(2.0 * dot));
            setPos(hitResult.getLocation().add(normal.scale(0.05)));
            setDeltaMovement(reflected);
            playSound(SoundEvents.TRIDENT_HIT_GROUND, 0.9F, 1.2F);

            this.bounces++;
            if (this.bounces >= this.tier.getMaxBounces()) {
                if (this.dispensed) {
                    dropAsItem();
                    return;
                }
                setReturning(true);
            }
        } else {
            Vec3 end = position().add(getDeltaMovement());
            setPos(end.x, end.y, end.z);
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        ACTIVE_DISCS.remove(this);
        super.remove(reason);
    }

    public static void recoverForPlayer(ServerPlayer player) {
        UUID playerId = player.getUUID();
        for (ThrowingDiscEntity disc : Set.copyOf(ACTIVE_DISCS)) {
            if (!disc.isRemoved() && playerId.equals(disc.ownerUUID)) {
                if (!player.getAbilities().instabuild) {
                    ItemStack returnStack = disc.getItem();
                    if (!player.getInventory().add(returnStack)) {
                        player.drop(returnStack, false);
                    }
                }
                disc.discard();
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("FlightTicks", this.flightTicks);
        compound.putInt("Bounces", this.bounces);
        compound.putBoolean("Returning", isReturning());
        compound.putBoolean("Dispensed", this.dispensed);
        compound.putString("Tier", this.tier.name());
        compound.putInt("ThrownHand", this.thrownHand.ordinal());
        if (this.ownerUUID != null) {
            compound.putUUID("OwnerUUID", this.ownerUUID);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.flightTicks = compound.getInt("FlightTicks");
        this.bounces = compound.getInt("Bounces");
        if (compound.contains("Returning")) {
            setReturning(compound.getBoolean("Returning"));
        }
        if (compound.contains("Dispensed")) {
            this.dispensed = compound.getBoolean("Dispensed");
        }
        if (compound.contains("Tier")) {
            try {
                this.tier = ThrowingDiscTier.valueOf(compound.getString("Tier"));
            } catch (Exception ignored) {
                this.tier = ThrowingDiscTier.IRON;
            }
        }
        if (compound.contains("ThrownHand")) {
            int handIdx = compound.getInt("ThrownHand");
            this.thrownHand = handIdx >= 0 && handIdx < InteractionHand.values().length ? InteractionHand.values()[handIdx] : InteractionHand.MAIN_HAND;
        }
        if (compound.hasUUID("OwnerUUID")) {
            this.ownerUUID = compound.getUUID("OwnerUUID");
        }
    }
}
