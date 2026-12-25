package com.smartstorage.client;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

public enum Category {
    BLOCKS("Bloques"), ORES("Minerales"), TOOLS("Herramientas"), WEAPONS("Armas"), ARMOR("Armaduras"),
    FOOD("Comida"), CROPS("Cultivos"), MATERIALS("Materiales"), POTIONS("Pociones"), REDSTONE("Redstone"),
    DECORATION("Decoración"), OTHER("Otros");

    public final String label;

    Category(String label) {
        this.label = label;
    }

    private static final Set<String> CROP = Set.of("wheat", "carrot", "potato", "beetroot", "sugar_cane", "cactus",
            "bamboo", "melon", "melon_slice", "pumpkin", "nether_wart", "cocoa_beans", "sweet_berries",
            "glow_berries", "kelp", "torchflower", "pitcher_pod", "pitcher_plant", "chorus_fruit", "apple");
    private static final Set<String> TOOL = Set.of("shears", "fishing_rod", "flint_and_steel", "brush", "compass",
            "recovery_compass", "clock", "spyglass", "lead", "name_tag", "bucket", "map", "filled_map",
            "bundle", "goat_horn", "carrot_on_a_stick", "warped_fungus_on_a_stick");
    private static final Set<String> WEAPON = Set.of("bow", "crossbow", "trident", "mace", "arrow", "spectral_arrow",
            "tipped_arrow", "wind_charge");
    private static final Set<String> ORE = Set.of("diamond", "emerald", "coal", "charcoal", "lapis_lazuli", "quartz",
            "amethyst_shard", "ancient_debris", "netherite_scrap", "raw_iron", "raw_gold", "raw_copper",
            "raw_iron_block", "raw_gold_block", "raw_copper_block");
    private static final Set<String> REDSTONE_IDS = Set.of("redstone", "redstone_torch", "redstone_block",
            "redstone_lamp", "repeater", "comparator", "piston", "sticky_piston", "observer", "hopper", "dispenser",
            "dropper", "lever", "tnt", "daylight_detector", "target", "note_block", "tripwire_hook", "crafter",
            "slime_block", "honey_block", "sculk_sensor", "calibrated_sculk_sensor", "trapped_chest", "lightning_rod");
    private static final Set<String> MATERIAL = Set.of("stick", "string", "leather", "paper", "book", "feather",
            "flint", "bone", "bone_meal", "gunpowder", "slime_ball", "blaze_rod", "blaze_powder", "ender_pearl",
            "ender_eye", "brick", "nether_brick", "clay_ball", "glowstone_dust", "prismarine_shard",
            "prismarine_crystals", "ink_sac", "glow_ink_sac", "rabbit_hide", "ghast_tear", "magma_cream",
            "nether_star", "shulker_shell", "phantom_membrane", "honeycomb", "echo_shard", "disc_fragment_5",
            "breeze_rod", "heavy_core", "armadillo_scute", "turtle_scute", "nautilus_shell", "heart_of_the_sea",
            "sugar", "egg", "snowball", "wool");
    private static final String[] DECOR = {"carpet", "banner", "painting", "item_frame", "_bed", "candle", "lantern",
            "torch", "_pane", "_sign", "flower_pot", "_head", "_skull", "chain", "armor_stand", "tulip", "orchid",
            "allium", "dandelion", "poppy", "peony", "lilac", "rose_bush", "sunflower", "_wool"};

    public static Category of(ItemStack stack) {
        String id = ItemNames.id(stack);
        String p = id.substring(id.indexOf(':') + 1);
        if (p.contains("potion") || p.equals("experience_bottle") || p.equals("ominous_bottle")) return POTIONS;
        if (CROP.contains(p) || p.endsWith("_seeds") || p.endsWith("_sapling")) return CROPS;
        if (stack.has(DataComponents.FOOD) || p.equals("cake")) return FOOD;
        if (WEAPON.contains(p) || p.endsWith("_sword") || p.endsWith("_spear")) return WEAPONS;
        if (TOOL.contains(p) || p.endsWith("_pickaxe") || p.endsWith("_axe") || p.endsWith("_shovel")
                || p.endsWith("_hoe") || p.endsWith("_bucket") || p.endsWith("_bundle")) return TOOLS;
        if (p.endsWith("_helmet") || p.endsWith("_chestplate") || p.endsWith("_leggings") || p.endsWith("_boots")
                || p.endsWith("_horse_armor") || p.endsWith("_nautilus_armor") || p.equals("wolf_armor")
                || p.equals("shield") || p.equals("elytra")) return ARMOR;
        if (ORE.contains(p) || p.endsWith("_ore") || p.endsWith("_ingot") || p.endsWith("_nugget")) return ORES;
        if (REDSTONE_IDS.contains(p) || p.endsWith("_button") || p.endsWith("_pressure_plate")
                || p.endsWith("rail")) return REDSTONE;
        if (MATERIAL.contains(p) || p.endsWith("_dye") || p.endsWith("_template")
                || p.endsWith("_pottery_sherd")) return MATERIALS;
        for (String part : DECOR) {
            if (p.contains(part)) return DECORATION;
        }
        return stack.getItem() instanceof BlockItem ? BLOCKS : OTHER;
    }
}
