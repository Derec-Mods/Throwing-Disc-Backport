package io.github.derexxd.throwing_disc;

import org.bukkit.ChatColor;
import org.bukkit.Material;

public enum DiscTier {
    COPPER("Copper Throwing Disc", ChatColor.GOLD, 5.0, 190, 5, "MUSIC_DISC_RELIC", "MUSIC_DISC_11", "COPPER_INGOT"),
    IRON("Iron Throwing Disc", ChatColor.WHITE, 6.0, 250, 5, "MUSIC_DISC_WAIT", "MUSIC_DISC_WAIT", "IRON_INGOT"),
    GOLDEN("Golden Throwing Disc", ChatColor.YELLOW, 4.5, 64, 5, "MUSIC_DISC_PIGSTEP", "MUSIC_DISC_PIGSTEP", "GOLD_INGOT"),
    DIAMOND("Diamond Throwing Disc", ChatColor.AQUA, 7.0, 1561, 5, "MUSIC_DISC_CAT", "MUSIC_DISC_CAT", "DIAMOND"),
    NETHERITE("Netherite Throwing Disc", ChatColor.DARK_PURPLE, 8.0, 2031, 5, "MUSIC_DISC_5", "MUSIC_DISC_STAL", "NETHERITE_INGOT"),
    CAPTAIN_AMERICA("Captain America's Shield", ChatColor.RED, 10.0, 3000, 10, "MUSIC_DISC_CHIRP", "MUSIC_DISC_CHIRP", "NETHERITE_INGOT");

    private String displayName;
    private ChatColor color;
    private double damage;
    private int durability;
    private int maxBounces;
    private String primaryDisc;
    private String fallbackDisc;
    private String ingredientName;

    DiscTier(String displayName, ChatColor color, double damage, int durability, int maxBounces, String primaryDisc, String fallbackDisc, String ingredientName) {
        this.displayName = displayName;
        this.color = color;
        this.damage = damage;
        this.durability = durability;
        this.maxBounces = maxBounces;
        this.primaryDisc = primaryDisc;
        this.fallbackDisc = fallbackDisc;
        this.ingredientName = ingredientName;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public ChatColor getColor() {
        return this.color;
    }

    public double getDamage() {
        return this.damage;
    }

    public int getDurability() {
        return this.durability;
    }

    public int getMaxBounces() {
        return this.maxBounces;
    }

    public Material getDiscMaterial() {
        Material mat = Material.matchMaterial(this.primaryDisc);
        if (mat != null) {
            return mat;
        }
        Material fallback = Material.matchMaterial(this.fallbackDisc);
        return fallback != null ? fallback : Material.MUSIC_DISC_CAT;
    }

    public Material getIngredientMaterial() {
        return Material.matchMaterial(this.ingredientName);
    }
}
