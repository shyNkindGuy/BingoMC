package com.shyNkindguy.bingo.icon;

import com.shyNkindguy.bingo.icon.presets.BlockIcons;
import com.shyNkindguy.bingo.icon.presets.ColoredIcons;
import com.shyNkindguy.bingo.icon.presets.FluidIcons;
import com.shyNkindguy.bingo.icon.presets.FoodIcons;
import org.bukkit.Material;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Registro de íconos del mapa por Material: al arrancar tiene los integrados (y ColoredIcons con el color real de
// cada material sin pedir RegistryAccess del servidor) y, apenas IconLoader carga el caché 16×16 de Minecraft
// 1.21.11, los reemplaza por las texturas oficiales.
public class IconRegistry {
    private static final Map<Material, IconDefinition> ICONS = new ConcurrentHashMap<>();
    private static final Map<Material, IconDefinition> FALLBACKS = new ConcurrentHashMap<>();
    private static final Map<Material, ClientTextureRef> CLIENT_TEXTURES = new ConcurrentHashMap<>();

    static {
        registerBuiltIns();
    }

    private static void registerBuiltIns() {
        register(Material.DIAMOND, BlockIcons.DIAMOND_GEM, IconCategory.ORE);
        register(Material.BREAD, FoodIcons.BREAD, IconCategory.FOOD);
        register(Material.BUCKET, FluidIcons.BUCKET_EMPTY, IconCategory.FLUID);
        register(Material.WATER_BUCKET, FluidIcons.WATER_BUCKET, IconCategory.FLUID);
        register(Material.LAVA_BUCKET, FluidIcons.LAVA_BUCKET, IconCategory.FLUID);
        register(Material.MILK_BUCKET, FluidIcons.MILK_BUCKET, IconCategory.FLUID);
    }

    private static void register(Material material, byte[][] pixels, IconCategory category) {
        ICONS.put(material, new IconDefinition(material.name().toLowerCase(Locale.ROOT), pixels, category));
    }

    // Registra las matrices 16×16 cargadas por IconLoader ("oak_log" → Material.OAK_LOG).
    public static int registerLoaded(Map<String, byte[][]> loaded) {
        int count = 0;
        for (Map.Entry<String, byte[][]> entry : loaded.entrySet()) {
            Material material = matchItemKey(entry.getKey());
            if (material != null && entry.getValue() != null) {
                ICONS.put(material, new IconDefinition(entry.getKey(), entry.getValue(), categorizeName(material.name())));
                count++;
            }
        }
        return count;
    }

    // Registra las rutas de textura del cliente ("minecraft:item/diamond.png" + avance) para la fuente del HUD.
    public static int registerClientTextures(Map<String, ClientTextureRef> refs) {
        int count = 0;
        for (Map.Entry<String, ClientTextureRef> entry : refs.entrySet()) {
            Material material = matchItemKey(entry.getKey());
            if (material != null && entry.getValue() != null) {
                CLIENT_TEXTURES.put(material, entry.getValue());
                count++;
            }
        }
        return count;
    }

    private static Material matchItemKey(String key) {
        Material material = Material.matchMaterial("minecraft:" + key);
        return material != null ? material : Material.matchMaterial(key);
    }

    public static IconDefinition get(Material material) {
        return material == null ? null : ICONS.get(material);
    }

    public static IconDefinition iconOrFallback(Material material) {
        IconDefinition icon = get(material);
        return icon != null ? icon : getFallback(material);
    }

    public static ClientTextureRef clientTexture(Material material) {
        return material == null ? null : CLIENT_TEXTURES.get(material);
    }

    public static IconDefinition getFallback(Material material) {
        return FALLBACKS.computeIfAbsent(material, mat -> new IconDefinition(
                "auto_" + mat.name().toLowerCase(Locale.ROOT),
                ColoredIcons.forMaterial(mat),
                categorizeName(mat.name())));
    }

    static IconCategory categorizeName(String name) {
        if (name.endsWith("_SWORD") || name.equals("BOW") || name.equals("CROSSBOW") || name.equals("TRIDENT")) {
            return IconCategory.WEAPON;
        }
        if (name.endsWith("_PICKAXE") || name.endsWith("_AXE") || name.endsWith("_SHOVEL")
                || name.endsWith("_HOE") || name.equals("SHEARS") || name.equals("FLINT_AND_STEEL")) {
            return IconCategory.TOOL;
        }
        if (name.contains("BUCKET")) return IconCategory.FLUID;
        if (name.endsWith("_DYE")) return IconCategory.DYE;
        if (name.contains("_ORE") || name.endsWith("_INGOT") || name.startsWith("RAW_")
                || name.equals("DIAMOND") || name.equals("EMERALD") || name.equals("COAL")
                || name.equals("LAPIS_LAZULI") || name.equals("REDSTONE")) {
            return IconCategory.ORE;
        }
        if (name.contains("APPLE") || name.contains("BREAD") || name.contains("BEEF")
                || name.contains("PORKCHOP") || name.contains("CHICKEN") || name.contains("MUTTON")
                || name.contains("STEW") || name.contains("CARROT") || name.contains("POTATO")) {
            return IconCategory.FOOD;
        }
        if (name.endsWith("_SAPLING") || name.equals("SUGAR_CANE") || name.equals("WHEAT")
                || name.equals("POPPY") || name.equals("DANDELION") || name.equals("CORNFLOWER")
                || name.equals("SUNFLOWER")) {
            return IconCategory.PLANT;
        }
        return IconCategory.BLOCK;
    }
}
