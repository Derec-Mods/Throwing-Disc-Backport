package io.github.derexxd.throwing_disc;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

public class ThrowingDiscPlugin extends JavaPlugin {
    public static String VISUAL_TAG = "throwing_disc_visual";

    private NamespacedKey tierKey;
    private NamespacedKey durabilityKey;
    private List<ActiveDisc> activeDiscs = new ArrayList<>();

    @Override
    public void onEnable() {
        this.tierKey = new NamespacedKey(this, "disc_tier");
        this.durabilityKey = new NamespacedKey(this, "disc_durability");

        cleanupOrphanedVisuals();
        DiscRecipeRegistry.registerAll(this);
        getServer().getPluginManager().registerEvents(new DiscListener(this), this);

        new BukkitRunnable() {
            @Override
            public void run() {
                tickDiscs();
            }
        }.runTaskTimer(this, 1L, 1L);
    }

    @Override
    public void onDisable() {
        for (ActiveDisc disc : new ArrayList<>(this.activeDiscs)) {
            disc.recoverOrDrop();
        }
        this.activeDiscs.clear();
        cleanupOrphanedVisuals();
    }

    public NamespacedKey getTierKey() {
        return this.tierKey;
    }

    public NamespacedKey getDurabilityKey() {
        return this.durabilityKey;
    }

    public void spawnDisc(Player thrower, DiscTier tier, ItemStack stack, boolean mainHand) {
        this.activeDiscs.add(new ActiveDisc(this, thrower, tier, stack, mainHand));
    }

    public void recoverForPlayer(Player player) {
        UUID playerId = player.getUniqueId();
        Iterator<ActiveDisc> it = this.activeDiscs.iterator();
        while (it.hasNext()) {
            ActiveDisc disc = it.next();
            if (playerId.equals(disc.getOwnerId())) {
                disc.recoverToPlayer(player);
                it.remove();
            }
        }
    }

    private void tickDiscs() {
        Iterator<ActiveDisc> it = this.activeDiscs.iterator();
        while (it.hasNext()) {
            ActiveDisc disc = it.next();
            if (!disc.tick()) {
                it.remove();
            }
        }
    }

    private void cleanupOrphanedVisuals() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getScoreboardTags().contains(VISUAL_TAG)) {
                    entity.remove();
                }
            }
        }
    }
}
