package io.github.derexxd.throwing_disc;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class ActiveDisc {
    private static Class<?> ITEM_DISPLAY_CLASS;
    private static Method SET_ITEM_STACK_METHOD;
    private static Method SET_TELEPORT_DURATION_METHOD;
    private static boolean DISPLAY_CHECKED = false;

    private ThrowingDiscPlugin plugin;
    private UUID ownerId;
    private DiscTier tier;
    private ItemStack sourceItem;
    private boolean mainHand;
    private boolean creativeThrow;

    private Location location;
    private Vector velocity;
    private int flightTicks = 0;
    private int bounces = 0;
    private int burningTicks = 0;
    private boolean returning = false;
    private Set<UUID> hitEntities = new HashSet<>();

    private Entity visualEntity;
    private boolean isItemDisplay = false;
    private float spinAngle = 0.0F;

    public ActiveDisc(ThrowingDiscPlugin plugin, Player thrower, DiscTier tier, ItemStack item, boolean mainHand) {
        this.plugin = plugin;
        this.ownerId = thrower.getUniqueId();
        this.tier = tier;
        this.sourceItem = item.clone();
        this.sourceItem.setAmount(1);
        this.mainHand = mainHand;
        this.creativeThrow = thrower.getGameMode() == GameMode.CREATIVE;

        this.location = thrower.getEyeLocation().subtract(0.0, 0.1, 0.0);
        this.velocity = thrower.getLocation().getDirection().normalize().multiply(1.1);

        spawnVisualEntity();
    }

    public UUID getOwnerId() {
        return this.ownerId;
    }

    public boolean tick() {
        this.flightTicks++;
        if (this.burningTicks > 0) {
            this.burningTicks--;
        }

        World world = this.location.getWorld();
        if (world == null || !this.location.getChunk().isLoaded() || this.visualEntity == null || !this.visualEntity.isValid()) {
            recoverOrDrop();
            return false;
        }

        if (this.flightTicks > 240) {
            recoverOrDrop();
            return false;
        }

        Player owner = Bukkit.getPlayer(this.ownerId);

        if (this.returning) {
            if (owner == null || !owner.isOnline() || owner.isDead() || !owner.getWorld().equals(world)) {
                dropItem();
                destroy();
                return false;
            }

            Location target = owner.getEyeLocation().subtract(0.0, 0.2, 0.0);
            Vector dir = target.toVector().subtract(this.location.toVector());

            if (dir.length() < 1.5) {
                if (!this.creativeThrow) {
                    ItemStack returnStack = damageDiscStack();
                    if (returnStack != null) {
                        giveOrDrop(owner, returnStack);
                    }
                }
                world.playSound(owner.getLocation(), Sound.ITEM_TRIDENT_RETURN, SoundCategory.PLAYERS, 0.6F, 1.0F);
                destroy();
                return false;
            }

            double speed = Math.min(1.2, 0.5 + (this.flightTicks * 0.02));
            Vector desired = dir.normalize().multiply(speed);
            this.velocity = this.velocity.add(desired.subtract(this.velocity).multiply(0.28));

            traceEntities(world, this.velocity.length());
            this.location.add(this.velocity);
            checkFireOrLava(world);
            updateVisual();
            return true;
        }

        if (this.flightTicks >= 25) {
            this.returning = true;
            this.hitEntities.clear();
            return true;
        }

        double rayLength = this.velocity.length();
        if (rayLength <= 0.0001) {
            this.returning = true;
            this.hitEntities.clear();
            return true;
        }

        Vector rayDir = this.velocity.clone().normalize();
        RayTraceResult blockHit = world.rayTraceBlocks(this.location, rayDir, rayLength, FluidCollisionMode.NEVER, true);
        double entityRayLimit = blockHit != null ? blockHit.getHitPosition().distance(this.location.toVector()) : rayLength;

        traceEntities(world, entityRayLimit);

        if (blockHit != null && blockHit.getHitBlock() != null && blockHit.getHitBlockFace() != null) {
            Block hitBlock = blockHit.getHitBlock();
            String blockName = hitBlock.getType().name();

            if ("BELL".equals(blockName)) {
                world.playSound(hitBlock.getLocation(), Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 2.0F, 1.0F);
            }

            if ("DECORATED_POT".equals(blockName)) {
                hitBlock.breakNaturally();
                this.location.add(this.velocity);
                checkFireOrLava(world);
                updateVisual();
                return true;
            }

            BlockFace face = blockHit.getHitBlockFace();
            Vector normal = new Vector(face.getModX(), face.getModY(), face.getModZ());
            double dot = this.velocity.dot(normal);

            if (dot < 0.0) {
                this.velocity = this.velocity.subtract(normal.clone().multiply(2.0 * dot));
                this.location = blockHit.getHitPosition().toLocation(world).add(normal.clone().multiply(0.05));
                world.playSound(this.location, Sound.ITEM_TRIDENT_HIT_GROUND, SoundCategory.PLAYERS, 0.9F, 1.2F);

                this.bounces++;
                if (this.bounces >= this.tier.getMaxBounces()) {
                    this.returning = true;
                    this.hitEntities.clear();
                }
            } else {
                this.location.add(this.velocity);
            }
        } else {
            this.location.add(this.velocity);
        }

        checkFireOrLava(world);
        updateVisual();
        return true;
    }

    public void recoverOrDrop() {
        Player owner = Bukkit.getPlayer(this.ownerId);
        if (owner != null && owner.isOnline() && !owner.isDead()) {
            recoverToPlayer(owner);
        } else {
            dropItem();
            destroy();
        }
    }

    public void recoverToPlayer(Player player) {
        if (!this.creativeThrow) {
            ItemStack returnStack = damageDiscStack();
            if (returnStack != null) {
                giveOrDrop(player, returnStack);
            }
        }
        destroy();
    }

    private void traceEntities(World world, double maxDist) {
        if (maxDist <= 0.0001) {
            return;
        }
        Vector dir = this.velocity.clone().normalize();
        RayTraceResult entityHit = world.rayTraceEntities(
                this.location,
                dir,
                maxDist,
                0.35,
                entity -> entity instanceof LivingEntity
                        && !entity.getUniqueId().equals(this.ownerId)
                        && !entity.isDead()
                        && !this.hitEntities.contains(entity.getUniqueId())
        );

        if (entityHit != null && entityHit.getHitEntity() instanceof LivingEntity) {
            LivingEntity target = (LivingEntity) entityHit.getHitEntity();
            this.hitEntities.add(target.getUniqueId());
            Player owner = Bukkit.getPlayer(this.ownerId);
            target.damage(this.tier.getDamage(), owner);
            if (this.burningTicks > 0) {
                target.setFireTicks(Math.max(target.getFireTicks(), 100));
            }
            world.playSound(target.getLocation(), Sound.ITEM_TRIDENT_HIT, SoundCategory.PLAYERS, 1.0F, 1.0F);
            world.spawnParticle(Particle.CRIT, target.getLocation().add(0.0, target.getHeight() * 0.5, 0.0), 12, 0.25, 0.25, 0.25, 0.15);
        }
    }

    private void checkFireOrLava(World world) {
        Material mat = this.location.getBlock().getType();
        String name = mat.name();
        if ("FIRE".equals(name) || "SOUL_FIRE".equals(name) || "LAVA".equals(name)) {
            this.burningTicks = 100;
        }
        if (this.burningTicks > 0) {
            world.spawnParticle(Particle.FLAME, this.location, 2, 0.05, 0.05, 0.05, 0.01);
        }
    }

    private ItemStack damageDiscStack() {
        ItemStack stack = this.sourceItem.clone();
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            Integer current = meta.getPersistentDataContainer().get(this.plugin.getDurabilityKey(), PersistentDataType.INTEGER);
            int remaining = current != null ? current - 1 : this.tier.getDurability() - 1;
            if (remaining <= 0) {
                World world = this.location.getWorld();
                if (world != null) {
                    world.playSound(this.location, Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 0.8F, 1.0F);
                }
                return null;
            }
            meta.getPersistentDataContainer().set(this.plugin.getDurabilityKey(), PersistentDataType.INTEGER, remaining);
            stack.setItemMeta(meta);
            DiscRecipeRegistry.updateDurabilityLore(stack, this.tier, remaining);
        }
        return stack;
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        PlayerInventory inv = player.getInventory();
        EquipmentSlot slot = this.mainHand ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        ItemStack currentHand = slot == EquipmentSlot.HAND ? inv.getItemInMainHand() : inv.getItemInOffHand();
        if (currentHand == null || currentHand.getType() == Material.AIR) {
            if (slot == EquipmentSlot.HAND) {
                inv.setItemInMainHand(stack);
            } else {
                inv.setItemInOffHand(stack);
            }
        } else {
            for (ItemStack leftover : inv.addItem(stack).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }
    }

    private void dropItem() {
        World world = this.location.getWorld();
        if (world != null && !this.creativeThrow) {
            ItemStack drop = damageDiscStack();
            if (drop != null) {
                world.dropItemNaturally(this.location, drop);
            }
        }
    }

    private void spawnVisualEntity() {
        World world = this.location.getWorld();
        if (world == null) {
            return;
        }
        initDisplayReflection();
        if (ITEM_DISPLAY_CLASS != null) {
            try {
                @SuppressWarnings("unchecked")
                Class<? extends Entity> displayClass = (Class<? extends Entity>) ITEM_DISPLAY_CLASS;
                this.visualEntity = world.spawn(this.location, displayClass);
                SET_ITEM_STACK_METHOD.invoke(this.visualEntity, this.sourceItem);
                if (SET_TELEPORT_DURATION_METHOD != null) {
                    SET_TELEPORT_DURATION_METHOD.invoke(this.visualEntity, 1);
                }
                this.visualEntity.setRotation(0.0F, 90.0F);
                this.visualEntity.addScoreboardTag(ThrowingDiscPlugin.VISUAL_TAG);
                this.isItemDisplay = true;
                return;
            } catch (Exception ignored) {
            }
        }

        ArmorStand stand = world.spawn(this.location.clone().subtract(0.0, 0.7, 0.0), ArmorStand.class);
        stand.setVisible(false);
        stand.setGravity(false);
        stand.setSmall(true);
        stand.setMarker(true);
        stand.setInvulnerable(true);
        stand.getEquipment().setHelmet(this.sourceItem);
        stand.setHeadPose(new EulerAngle(Math.toRadians(90.0), 0.0, 0.0));
        stand.addScoreboardTag(ThrowingDiscPlugin.VISUAL_TAG);
        this.visualEntity = stand;
        this.isItemDisplay = false;
    }

    private void updateVisual() {
        this.spinAngle = (this.spinAngle + 40.0F) % 360.0F;
        if (this.isItemDisplay) {
            this.visualEntity.teleport(this.location);
            this.visualEntity.setRotation(this.spinAngle, 90.0F);
        } else if (this.visualEntity instanceof ArmorStand) {
            ArmorStand stand = (ArmorStand) this.visualEntity;
            stand.teleport(this.location.clone().subtract(0.0, 0.7, 0.0));
            stand.setHeadPose(new EulerAngle(Math.toRadians(90.0), Math.toRadians(this.spinAngle), 0.0));
        }
    }

    private void destroy() {
        if (this.visualEntity != null && this.visualEntity.isValid()) {
            this.visualEntity.remove();
        }
    }

    private static void initDisplayReflection() {
        if (DISPLAY_CHECKED) {
            return;
        }
        DISPLAY_CHECKED = true;
        try {
            ITEM_DISPLAY_CLASS = Class.forName("org.bukkit.entity.ItemDisplay");
            SET_ITEM_STACK_METHOD = ITEM_DISPLAY_CLASS.getMethod("setItemStack", ItemStack.class);
            try {
                Class<?> displayClass = Class.forName("org.bukkit.entity.Display");
                SET_TELEPORT_DURATION_METHOD = displayClass.getMethod("setTeleportDuration", int.class);
            } catch (Exception ignored) {
            }
        } catch (Exception ignored) {
            ITEM_DISPLAY_CLASS = null;
        }
    }
}
