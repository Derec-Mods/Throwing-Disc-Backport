package io.github.derexxd.throwing_disc;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.SmithingRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.lang.reflect.Constructor;
import java.util.Arrays;

public class DiscRecipeRegistry {
    public static void registerAll(ThrowingDiscPlugin plugin) {
        registerCrossRecipe(plugin, DiscTier.COPPER);
        registerCrossRecipe(plugin, DiscTier.IRON);
        registerCrossRecipe(plugin, DiscTier.GOLDEN);
        registerCrossRecipe(plugin, DiscTier.DIAMOND);
        registerCaptainAmericaRecipe(plugin);
        registerNetheriteSmithing(plugin);
    }

    public static ItemStack createDiscItem(ThrowingDiscPlugin plugin, DiscTier tier, int remainingDurability) {
        ItemStack stack = new ItemStack(tier.getDiscMaterial());
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(tier.getColor() + tier.getDisplayName());
            meta.addItemFlags(ItemFlag.values());
            meta.setLore(Arrays.asList(
                    ChatColor.GRAY + "Damage: " + ChatColor.WHITE + tier.getDamage(),
                    ChatColor.GRAY + "Max Bounces: " + ChatColor.WHITE + tier.getMaxBounces(),
                    ChatColor.GRAY + "Durability: " + ChatColor.WHITE + remainingDurability + " / " + tier.getDurability()
            ));
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(plugin.getTierKey(), PersistentDataType.STRING, tier.name());
            pdc.set(plugin.getDurabilityKey(), PersistentDataType.INTEGER, remainingDurability);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public static void updateDurabilityLore(ItemStack stack, DiscTier tier, int remainingDurability) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Damage: " + ChatColor.WHITE + tier.getDamage(),
                ChatColor.GRAY + "Max Bounces: " + ChatColor.WHITE + tier.getMaxBounces(),
                ChatColor.GRAY + "Durability: " + ChatColor.WHITE + remainingDurability + " / " + tier.getDurability()
        ));
        stack.setItemMeta(meta);
    }

    private static void registerCrossRecipe(ThrowingDiscPlugin plugin, DiscTier tier) {
        Material ingredient = tier.getIngredientMaterial();
        if (ingredient == null) {
            return;
        }
        NamespacedKey key = new NamespacedKey(plugin, tier.name().toLowerCase() + "_throwing_disc");
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, createDiscItem(plugin, tier, tier.getDurability()));
        recipe.shape(" I ", "I I", " I ");
        recipe.setIngredient('I', ingredient);
        Bukkit.addRecipe(recipe);
    }

    private static void registerCaptainAmericaRecipe(ThrowingDiscPlugin plugin) {
        NamespacedKey key = new NamespacedKey(plugin, "captain_america_shield");
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, createDiscItem(plugin, DiscTier.CAPTAIN_AMERICA, DiscTier.CAPTAIN_AMERICA.getDurability()));
        recipe.shape("RNR", "NSN", "BNB");
        recipe.setIngredient('R', Material.RED_DYE);
        recipe.setIngredient('N', Material.NETHERITE_INGOT);
        recipe.setIngredient('S', Material.SHIELD);
        recipe.setIngredient('B', Material.BLUE_DYE);
        Bukkit.addRecipe(recipe);
    }

    private static void registerNetheriteSmithing(ThrowingDiscPlugin plugin) {
        NamespacedKey key = new NamespacedKey(plugin, "netherite_throwing_disc_smithing");
        Bukkit.removeRecipe(key);
        ItemStack result = createDiscItem(plugin, DiscTier.NETHERITE, DiscTier.NETHERITE.getDurability());
        RecipeChoice base = new RecipeChoice.ExactChoice(createDiscItem(plugin, DiscTier.DIAMOND, DiscTier.DIAMOND.getDurability()));
        RecipeChoice addition = new RecipeChoice.MaterialChoice(Material.NETHERITE_INGOT);

        Material template = Material.matchMaterial("NETHERITE_UPGRADE_SMITHING_TEMPLATE");
        if (template != null) {
            try {
                Class<?> transformClass = Class.forName("org.bukkit.inventory.SmithingTransformRecipe");
                Constructor<?> ctor = transformClass.getConstructor(
                        NamespacedKey.class,
                        ItemStack.class,
                        RecipeChoice.class,
                        RecipeChoice.class,
                        RecipeChoice.class
                );
                Object recipe = ctor.newInstance(key, result, new RecipeChoice.MaterialChoice(template), base, addition);
                Bukkit.addRecipe((org.bukkit.inventory.Recipe) recipe);
                return;
            } catch (Exception ignored) {
            }
        }

        try {
            SmithingRecipe recipe = new SmithingRecipe(key, result, base, addition);
            Bukkit.addRecipe(recipe);
        } catch (Throwable ignored) {
        }
    }
}
