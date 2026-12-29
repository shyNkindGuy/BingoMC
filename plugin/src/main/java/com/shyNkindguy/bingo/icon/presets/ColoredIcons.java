package com.shyNkindguy.bingo.icon.presets;

import com.shyNkindguy.bingo.ui.BingoPalette;
import org.bukkit.Material;
import org.bukkit.map.MapPalette;

import java.awt.Color;

// Íconos procedimentales con color real por material para funcionar 100 % sin conexión (y antes de que
// IconLoader termine de cachear las texturas 16×16 oficiales de Minecraft). No usa Material.isBlock() ni
// Material.isEdible(), así corre también en tests sin servidor.
public final class ColoredIcons {

    private static final byte o = BingoPalette.TRANSPARENT;
    private static final byte B = MapPalette.DARK_GRAY;
    private static final byte W = BingoPalette.WOOD;
    private static final byte K = BingoPalette.OUTLINE;

    private ColoredIcons() {
    }

    public static byte[][] forMaterial(Material material) {
        String name = material.name();
        byte primary = colorOf(name);
        byte highlight = brighten(primary);
        byte shadow = darken(primary);

        if (name.endsWith("_PICKAXE")) return recolorTool(PICKAXE, primary, highlight);
        if (name.endsWith("_AXE")) return recolorTool(AXE, primary, highlight);
        if (name.endsWith("_SHOVEL")) return recolorTool(SHOVEL, primary, highlight);
        if (name.endsWith("_SWORD")) return recolorTool(SWORD, primary, highlight);
        if (name.endsWith("_HOE")) return recolorTool(HOE, primary, highlight);
        if (name.equals("BOW") || name.equals("CROSSBOW")) return BOW;
        if (name.equals("ARROW") || name.endsWith("_ARROW")) return ARROW;
        if (name.equals("SHIELD")) return SHIELD;
        if (name.equals("SHEARS")) return SHEARS;
        if (name.equals("FLINT_AND_STEEL")) return FLINT_AND_STEEL;
        if (name.contains("COMPASS") || name.equals("CLOCK")) return dial(primary, name.equals("CLOCK") ? rgb(255, 215, 60) : MapPalette.RED);
        if (name.endsWith("_HELMET") || name.equals("TURTLE_HELMET")) return shaped(HELMET, primary, highlight, shadow);
        if (name.endsWith("_BOOTS")) return shaped(BOOTS, primary, highlight, shadow);
        if (name.endsWith("_CHESTPLATE") || name.endsWith("_LEGGINGS")) return shaped(ARMOR, primary, highlight, shadow);
        if (name.endsWith("_INGOT") || name.endsWith("_BRICK")) return shaped(INGOT, primary, highlight, shadow);
        if (name.startsWith("RAW_") || name.equals("COAL") || name.equals("CHARCOAL") || name.equals("FLINT")
                || name.endsWith("_SHARD") || name.equals("LAPIS_LAZULI") || name.equals("EMERALD")
                || name.equals("QUARTZ")) {
            return shaped(GEM, primary, highlight, shadow);
        }
        if (name.equals("REDSTONE") || name.equals("GUNPOWDER") || name.equals("SUGAR")
                || name.equals("GLOWSTONE_DUST") || name.endsWith("_DYE")) {
            return shaped(DYE, primary, highlight, shadow);
        }
        if (name.endsWith("_WOOL") || name.endsWith("_CONCRETE") || name.endsWith("_TERRACOTTA")) {
            return texturedBlock(primary, highlight, shadow);
        }
        if (name.contains("GLASS")) return glassBlock(primary, highlight);
        if (name.endsWith("_BED")) return bed(primary);
        if (name.endsWith("_BOAT") || name.endsWith("_RAFT")) return shaped(BOAT, primary, highlight, shadow);
        if (name.endsWith("_LOG") || name.endsWith("_WOOD") || name.endsWith("_STEM")) {
            return shaped(LOG, primary, highlight, shadow);
        }
        if (name.equals("BARREL") || name.equals("CHEST") || name.equals("COMPOSTER")) {
            return barrel(primary, shadow, name.equals("COMPOSTER"));
        }
        if (name.equals("TORCH") || name.equals("SOUL_TORCH") || name.equals("REDSTONE_TORCH")) {
            byte flame = name.startsWith("SOUL") ? rgb(80, 220, 240) : name.startsWith("REDSTONE") ? MapPalette.RED : rgb(255, 200, 50);
            return torch(flame);
        }
        if (name.equals("APPLE") || name.equals("GOLDEN_APPLE") || name.equals("ENCHANTED_GOLDEN_APPLE")) {
            return shaped(APPLE, primary, highlight, shadow);
        }
        if (name.contains("BEEF") || name.contains("PORKCHOP") || name.contains("MUTTON")
                || name.contains("CHICKEN") || name.contains("COD") || name.contains("SALMON")) {
            return shaped(MEAT, primary, highlight, shadow);
        }
        if (name.equals("ZOMBIE_HEAD")) return mobHead(rgb(85, 145, 65), rgb(55, 100, 45), K);
        if (name.equals("CREEPER_HEAD")) return creeperHead();
        if (name.equals("SKELETON_SKULL") || name.equals("WITHER_SKELETON_SKULL")) {
            boolean wither = name.startsWith("WITHER");
            return mobHead(wither ? rgb(60, 60, 60) : rgb(230, 230, 225), wither ? rgb(35, 35, 35) : rgb(180, 180, 175), K);
        }
        if (name.endsWith("_SPAWN_EGG")) return shaped(EGG, primary, highlight, shadow);
        if (name.equals("ENDER_PEARL") || name.equals("ENDER_EYE") || name.equals("HEART_OF_THE_SEA")
                || name.equals("SLIME_BALL") || name.equals("SNOWBALL") || name.equals("SPIDER_EYE")) {
            return shaped(ORB, primary, highlight, shadow);
        }
        if (name.equals("BOOK") || name.equals("WRITABLE_BOOK") || name.equals("ENCHANTED_BOOK")) {
            return book(name.startsWith("ENCHANTED") ? rgb(170, 90, 220) : rgb(140, 85, 45));
        }
        if (name.equals("POPPY") || name.equals("DANDELION") || name.equals("CORNFLOWER")
                || name.equals("OXEYE_DAISY") || name.equals("AZURE_BLUET") || name.equals("ALLIUM")
                || name.equals("SUNFLOWER") || name.endsWith("_TULIP") || name.endsWith("_ORCHID")) {
            return flower(primary);
        }
        if (name.equals("SUGAR_CANE") || name.equals("WHEAT") || name.equals("BAMBOO")) {
            return reeds(primary, highlight);
        }
        if (name.equals("FEATHER") || name.equals("BONE") || name.equals("STICK") || name.equals("BLAZE_ROD")
                || name.equals("STRING") || name.equals("RABBIT_FOOT") || name.equals("LEATHER")
                || name.equals("NAUTILUS_SHELL") || name.equals("BOWL") || name.equals("SPYGLASS")
                || name.equals("LIGHTNING_ROD")) {
            return shaped(ROD_OR_ITEM, primary, highlight, shadow);
        }
        if (name.equals("PUMPKIN") || name.equals("CARVED_PUMPKIN") || name.equals("MELON")) {
            return texturedBlock(primary, highlight, shadow);
        }
        if (name.contains("_ORE") || name.equals("ANCIENT_DEBRIS")) {
            return oreBlock(primary);
        }
        return texturedBlock(primary, highlight, shadow);
    }

    private static byte colorOf(String name) {
        if (name.startsWith("WHITE_") || name.equals("QUARTZ") || name.equals("BONE") || name.equals("STRING")
                || name.equals("FEATHER") || name.equals("SUGAR") || name.equals("OXEYE_DAISY")
                || name.equals("AZURE_BLUET") || name.equals("DIORITE") || name.equals("IRON_BARS")) {
            return rgb(235, 235, 235);
        }
        if (name.startsWith("ORANGE_") || name.contains("COPPER") || name.contains("PUMPKIN")
                || name.equals("LIGHTNING_ROD") || name.equals("RABBIT_FOOT") || name.equals("SPYGLASS")) {
            return rgb(215, 120, 50);
        }
        if (name.startsWith("MAGENTA_") || name.equals("ALLIUM")) return rgb(190, 75, 185);
        if (name.startsWith("LIGHT_BLUE_") || name.contains("DIAMOND") || name.equals("HEART_OF_THE_SEA")
                || name.contains("PRISMARINE")) {
            return rgb(85, 215, 225);
        }
        if (name.startsWith("YELLOW_") || name.contains("GOLD") || name.equals("DANDELION")
                || name.equals("SUNFLOWER") || name.equals("WHEAT") || name.equals("GLOWSTONE_DUST")
                || name.equals("BLAZE_ROD") || name.equals("TOTEM_OF_UNDYING")) {
            return rgb(245, 205, 55);
        }
        if (name.startsWith("LIME_") || name.equals("SLIME_BALL") || name.equals("SUGAR_CANE")
                || name.equals("MELON")) {
            return rgb(125, 205, 45);
        }
        if (name.startsWith("PINK_") || name.contains("PORKCHOP") || name.equals("NAUTILUS_SHELL")) {
            return rgb(235, 145, 165);
        }
        if (name.startsWith("DARK_GRAY_") || name.startsWith("GRAY_") || name.contains("NETHERITE")
                || name.equals("FLINT") || name.equals("GUNPOWDER") || name.contains("DEEPSLATE")) {
            return rgb(80, 80, 85);
        }
        if (name.startsWith("LIGHT_GRAY_") || name.contains("IRON") || name.equals("COBBLESTONE")
                || name.startsWith("STONE") || name.equals("CLAY_BALL") || name.contains("SKELETON")) {
            return rgb(165, 165, 170);
        }
        if (name.startsWith("CYAN_") || name.equals("ENDER_PEARL") || name.equals("ECHO_SHARD")
                || name.contains("WARPED")) {
            return rgb(35, 145, 150);
        }
        if (name.startsWith("PURPLE_") || name.contains("AMETHYST") || name.equals("OBSIDIAN")
                || name.contains("WITCH") || name.contains("ENDERMAN")) {
            return rgb(130, 60, 185);
        }
        if (name.startsWith("BLUE_") || name.contains("LAPIS") || name.equals("CORNFLOWER")
                || name.contains("WATER")) {
            return rgb(55, 85, 195);
        }
        if (name.startsWith("BROWN_") || name.contains("OAK") || name.contains("SPRUCE")
                || name.contains("ACACIA") || name.contains("BIRCH") || name.contains("JUNGLE")
                || name.contains("MANGROVE") || name.equals("BARREL") || name.equals("COMPOSTER")
                || name.equals("LEATHER") || name.contains("BEEF") || name.equals("BOWL")
                || name.equals("STICK") || name.contains("COW")) {
            return rgb(135, 90, 50);
        }
        if (name.startsWith("GREEN_") || name.contains("EMERALD") || name.contains("TURTLE")
                || name.contains("ZOMBIE") || name.contains("CREEPER") || name.contains("CACTUS")) {
            return rgb(60, 165, 65);
        }
        if (name.startsWith("RED_") || name.contains("REDSTONE") || name.equals("APPLE")
                || name.equals("POPPY") || name.equals("SPIDER_EYE") || name.contains("NETHERRACK")
                || name.contains("CRIMSON")) {
            return rgb(195, 45, 45);
        }
        if (name.startsWith("BLACK_") || name.contains("COAL") || name.contains("SPIDER")) {
            return rgb(40, 40, 45);
        }
        if (name.contains("SAND")) return rgb(225, 215, 155);
        if (name.contains("GLASS")) return rgb(185, 225, 240);
        return rgb(150, 150, 155);
    }

    private static byte rgb(int r, int g, int b) {
        byte matched = MapPalette.matchColor(r, g, b);
        return matched == 0 ? B : matched;
    }

    private static byte brighten(byte base) {
        Color c = MapPalette.getColor(base);
        return rgb(Math.min(255, c.getRed() + 38), Math.min(255, c.getGreen() + 38), Math.min(255, c.getBlue() + 38));
    }

    private static byte darken(byte base) {
        Color c = MapPalette.getColor(base);
        return rgb(Math.max(0, c.getRed() - 42), Math.max(0, c.getGreen() - 42), Math.max(0, c.getBlue() - 42));
    }

    // Plantillas 8×8: 0 = transparente, 1 = primario, 2 = brillo, 3 = sombra, 4 = madera, 5 = borde oscuro
    private static final int[][] PICKAXE = {
            {0, 2, 1, 1, 1, 1, 0, 0},
            {1, 0, 0, 4, 0, 0, 1, 0},
            {0, 0, 0, 4, 0, 0, 1, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] AXE = {
            {0, 2, 1, 1, 0, 0, 0, 0},
            {2, 1, 1, 4, 1, 0, 0, 0},
            {1, 1, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] SHOVEL = {
            {0, 0, 2, 1, 1, 0, 0, 0},
            {0, 0, 2, 1, 1, 0, 0, 0},
            {0, 0, 0, 1, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] SWORD = {
            {0, 0, 0, 0, 0, 0, 2, 1},
            {0, 0, 0, 0, 0, 2, 1, 1},
            {0, 0, 0, 0, 2, 1, 1, 0},
            {0, 0, 0, 2, 1, 1, 0, 0},
            {0, 1, 2, 1, 1, 0, 0, 0},
            {0, 0, 1, 1, 0, 0, 0, 0},
            {0, 4, 0, 1, 0, 0, 0, 0},
            {4, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] HOE = {
            {0, 2, 1, 1, 1, 0, 0, 0},
            {0, 1, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] INGOT = {
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 3, 3, 3, 3, 3, 0},
            {0, 3, 2, 2, 1, 1, 3, 0},
            {3, 2, 1, 1, 1, 3, 0, 0},
            {3, 3, 3, 3, 3, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] GEM = {
            {0, 0, 3, 1, 1, 3, 0, 0},
            {0, 3, 2, 2, 1, 1, 3, 0},
            {3, 2, 2, 1, 1, 1, 1, 3},
            {3, 1, 1, 1, 1, 1, 3, 0},
            {0, 3, 1, 1, 1, 3, 0, 0},
            {0, 0, 3, 1, 3, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] DYE = {
            {0, 0, 0, 1, 0, 0, 0, 0},
            {0, 0, 2, 1, 1, 0, 0, 0},
            {0, 2, 2, 1, 1, 3, 0, 0},
            {0, 2, 1, 1, 1, 3, 0, 0},
            {0, 1, 1, 1, 3, 3, 0, 0},
            {0, 0, 3, 3, 3, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] HELMET = {
            {0, 3, 1, 1, 1, 1, 3, 0},
            {3, 2, 2, 1, 1, 1, 1, 3},
            {3, 2, 1, 1, 1, 1, 1, 3},
            {3, 1, 3, 3, 3, 3, 1, 3},
            {3, 1, 0, 0, 0, 0, 1, 3},
            {0, 3, 0, 0, 0, 0, 3, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] BOOTS = {
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 3, 1, 3, 0, 3, 1, 3},
            {0, 3, 2, 3, 0, 3, 2, 3},
            {0, 3, 1, 3, 0, 3, 1, 3},
            {3, 1, 1, 3, 3, 1, 1, 3},
            {3, 3, 3, 3, 3, 3, 3, 3},
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] ARMOR = {
            {3, 1, 3, 0, 0, 3, 1, 3},
            {3, 2, 1, 3, 3, 1, 1, 3},
            {3, 2, 1, 1, 1, 1, 1, 3},
            {0, 3, 1, 1, 1, 1, 3, 0},
            {0, 3, 1, 1, 1, 1, 3, 0},
            {0, 3, 3, 3, 3, 3, 3, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] APPLE = {
            {0, 0, 0, 4, 0, 0, 0, 0},
            {0, 3, 1, 3, 1, 3, 0, 0},
            {3, 2, 2, 1, 1, 1, 3, 0},
            {3, 2, 1, 1, 1, 1, 3, 0},
            {3, 1, 1, 1, 1, 1, 3, 0},
            {0, 3, 1, 3, 1, 3, 0, 0},
            {0, 0, 3, 0, 3, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] MEAT = {
            {0, 0, 3, 3, 3, 0, 0, 0},
            {0, 3, 2, 2, 1, 3, 0, 0},
            {3, 2, 1, 1, 1, 1, 3, 0},
            {3, 1, 1, 1, 1, 1, 3, 0},
            {0, 3, 1, 1, 1, 3, 0, 0},
            {0, 0, 3, 3, 0, 4, 4, 0},
            {0, 0, 0, 0, 0, 4, 4, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] BOAT = {
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
            {3, 0, 0, 0, 0, 0, 0, 3},
            {3, 2, 1, 1, 1, 1, 2, 3},
            {3, 1, 3, 3, 3, 3, 1, 3},
            {0, 3, 1, 1, 1, 1, 3, 0},
            {0, 0, 3, 3, 3, 3, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] LOG = {
            {0, 3, 3, 3, 3, 3, 3, 0},
            {3, 2, 2, 1, 1, 2, 2, 3},
            {3, 1, 3, 1, 1, 3, 1, 3},
            {3, 1, 3, 1, 1, 3, 1, 3},
            {3, 1, 3, 1, 1, 3, 1, 3},
            {3, 1, 3, 1, 1, 3, 1, 3},
            {3, 1, 1, 3, 3, 1, 1, 3},
            {0, 3, 3, 3, 3, 3, 3, 0},
    };
    private static final int[][] EGG = {
            {0, 0, 0, 3, 3, 0, 0, 0},
            {0, 0, 3, 2, 1, 3, 0, 0},
            {0, 3, 2, 1, 3, 1, 3, 0},
            {0, 3, 1, 3, 1, 1, 3, 0},
            {0, 3, 1, 1, 1, 3, 3, 0},
            {0, 3, 3, 1, 1, 1, 3, 0},
            {0, 0, 3, 3, 3, 3, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] ORB = {
            {0, 0, 3, 3, 3, 3, 0, 0},
            {0, 3, 2, 2, 1, 1, 3, 0},
            {3, 2, 2, 1, 1, 1, 1, 3},
            {3, 2, 1, 1, 1, 1, 1, 3},
            {3, 1, 1, 1, 1, 1, 3, 3},
            {0, 3, 1, 1, 3, 3, 3, 0},
            {0, 0, 3, 3, 3, 3, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };
    private static final int[][] ROD_OR_ITEM = {
            {0, 0, 0, 0, 0, 2, 1, 0},
            {0, 0, 0, 0, 2, 1, 3, 0},
            {0, 0, 0, 2, 1, 3, 0, 0},
            {0, 0, 2, 1, 3, 0, 0, 0},
            {0, 2, 1, 3, 0, 0, 0, 0},
            {0, 1, 3, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0, 0, 0},
    };

    private static final byte S = rgb(210, 210, 215);
    private static final byte[][] BOW = {
            {o, o, W, W, S, o, o, o},
            {o, W, o, o, S, o, o, o},
            {W, o, o, o, S, o, o, o},
            {W, o, o, o, S, o, o, o},
            {W, o, o, o, S, o, o, o},
            {o, W, o, o, S, o, o, o},
            {o, o, W, W, S, o, o, o},
            {o, o, o, o, o, o, o, o},
    };
    private static final byte[][] ARROW = {
            {o, o, o, o, o, S, S, S},
            {o, o, o, o, o, o, W, S},
            {o, o, o, o, o, W, o, S},
            {o, o, o, o, W, o, o, o},
            {o, o, o, W, o, o, o, o},
            {o, S, W, o, o, o, o, o},
            {S, S, o, o, o, o, o, o},
            {S, o, S, o, o, o, o, o},
    };
    private static final byte[][] SHIELD = {
            {B, S, S, S, S, S, S, B},
            {B, W, W, W, W, W, W, B},
            {B, W, W, S, S, W, W, B},
            {B, W, W, S, S, W, W, B},
            {B, W, W, W, W, W, W, B},
            {o, B, W, W, W, W, B, o},
            {o, o, B, W, W, B, o, o},
            {o, o, o, B, B, o, o, o},
    };
    private static final byte[][] SHEARS = {
            {o, o, o, o, S, S, o, o},
            {o, o, o, S, S, o, S, S},
            {o, o, o, S, o, S, S, o},
            {o, o, B, B, S, o, o, o},
            {o, MapPalette.RED, B, B, o, o, o, o},
            {MapPalette.RED, o, o, MapPalette.RED, o, o, o, o},
            {o, o, MapPalette.RED, o, o, o, o, o},
            {o, o, o, o, o, o, o, o},
    };
    private static final byte[][] FLINT_AND_STEEL = {
            {o, S, S, S, o, o, o, o},
            {S, S, o, o, o, o, o, o},
            {S, o, o, o, B, B, o, o},
            {S, S, o, B, B, K, B, o},
            {o, o, o, B, K, K, B, o},
            {o, o, o, o, B, B, o, o},
            {o, o, o, o, o, o, o, o},
            {o, o, o, o, o, o, o, o},
    };

    private static byte[][] recolorTool(int[][] shape, byte primary, byte highlight) {
        return shaped(shape, primary, highlight, darken(primary));
    }

    private static byte[][] shaped(int[][] shape, byte primary, byte highlight, byte shadow) {
        byte[][] out = new byte[8][8];
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                out[y][x] = switch (shape[y][x]) {
                    case 1 -> primary;
                    case 2 -> highlight;
                    case 3 -> shadow;
                    case 4 -> W;
                    case 5 -> B;
                    default -> o;
                };
            }
        }
        return out;
    }

    private static byte[][] texturedBlock(byte primary, byte highlight, byte shadow) {
        byte[][] out = new byte[8][8];
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                boolean border = x == 0 || y == 0 || x == 7 || y == 7;
                out[y][x] = border ? shadow : ((x + y) % 3 == 0 ? highlight : primary);
            }
        }
        return out;
    }

    private static byte[][] glassBlock(byte frame, byte shine) {
        byte[][] out = new byte[8][8];
        for (int i = 0; i < 8; i++) {
            out[0][i] = frame;
            out[7][i] = frame;
            out[i][0] = frame;
            out[i][7] = frame;
        }
        out[2][2] = shine;
        out[3][2] = shine;
        out[2][3] = shine;
        out[5][5] = shine;
        return out;
    }

    private static byte[][] oreBlock(byte vein) {
        byte stone = rgb(130, 130, 135);
        byte border = rgb(90, 90, 95);
        byte[][] out = texturedBlock(stone, stone, border);
        out[2][2] = vein;
        out[2][3] = vein;
        out[3][5] = vein;
        out[4][4] = vein;
        out[5][2] = vein;
        out[5][5] = vein;
        return out;
    }

    private static byte[][] barrel(byte wood, byte dark, boolean openTop) {
        byte band = openTop ? rgb(85, 160, 65) : B;
        byte[][] out = texturedBlock(wood, brighten(wood), dark);
        for (int x = 1; x < 7; x++) {
            out[2][x] = band;
            out[5][x] = dark;
        }
        return out;
    }

    private static byte[][] bed(byte blanket) {
        byte pillow = rgb(240, 240, 240);
        byte[][] out = new byte[8][8];
        for (int x = 0; x < 8; x++) {
            out[3][x] = x < 3 ? pillow : blanket;
            out[4][x] = x < 2 ? pillow : blanket;
            out[5][x] = W;
        }
        out[6][1] = W;
        out[6][6] = W;
        return out;
    }

    private static byte[][] torch(byte flame) {
        byte[][] out = new byte[8][8];
        out[1][3] = brighten(flame);
        out[2][3] = flame;
        out[2][4] = flame;
        for (int y = 3; y <= 6; y++) out[y][3] = W;
        return out;
    }

    private static byte[][] dial(byte rim, byte needle) {
        byte face = rgb(230, 230, 230);
        byte[][] out = shaped(ORB, face, face, darken(rim));
        out[2][3] = needle;
        out[3][3] = needle;
        out[3][4] = needle;
        return out;
    }

    private static byte[][] book(byte cover) {
        byte pages = rgb(240, 235, 215);
        byte[][] out = new byte[8][8];
        for (int y = 1; y <= 6; y++) {
            for (int x = 1; x <= 6; x++) {
                out[y][x] = x == 6 ? pages : cover;
            }
        }
        out[3][3] = rgb(245, 205, 55);
        return out;
    }

    private static byte[][] flower(byte petal) {
        byte stem = rgb(65, 160, 55);
        byte center = rgb(245, 210, 60);
        byte[][] out = new byte[8][8];
        out[1][3] = petal;
        out[2][2] = petal;
        out[2][3] = center;
        out[2][4] = petal;
        out[3][3] = petal;
        for (int y = 4; y <= 6; y++) out[y][3] = stem;
        out[5][4] = stem;
        return out;
    }

    private static byte[][] reeds(byte main, byte light) {
        byte[][] out = new byte[8][8];
        for (int y = 1; y <= 6; y++) {
            out[y][2] = y % 2 == 0 ? light : main;
            out[y][4] = y % 2 == 1 ? light : main;
            if (y >= 2) out[y][6] = main;
        }
        return out;
    }

    private static byte[][] mobHead(byte skin, byte shade, byte eyes) {
        byte[][] out = texturedBlock(skin, skin, shade);
        out[3][2] = eyes;
        out[3][5] = eyes;
        out[5][3] = shade;
        out[5][4] = shade;
        return out;
    }

    private static byte[][] creeperHead() {
        byte skin = rgb(75, 185, 65);
        byte[][] out = texturedBlock(skin, rgb(105, 210, 90), rgb(45, 130, 40));
        out[2][2] = K;
        out[2][5] = K;
        out[4][3] = K;
        out[4][4] = K;
        out[5][2] = K;
        out[5][3] = K;
        out[5][4] = K;
        out[5][5] = K;
        out[6][2] = K;
        out[6][5] = K;
        return out;
    }
}
