package com.shyNkindguy.bingo.ui.hud;

import com.shyNkindguy.bingo.adapter.Keys;
import com.shyNkindguy.bingo.core.achievement.Achievement;
import com.shyNkindguy.bingo.core.catalog.Catalog;
import com.shyNkindguy.bingo.core.item.SpecialItem;
import com.shyNkindguy.bingo.core.status.ItemSet;
import com.shyNkindguy.bingo.core.task.SetTask;
import com.shyNkindguy.bingo.core.task.Task;
import com.shyNkindguy.bingo.icon.ClientTextureRef;
import com.shyNkindguy.bingo.icon.IconLoader;
import com.shyNkindguy.bingo.icon.IconRegistry;
import com.shyNkindguy.bingo.icon.TaskIcons;
import com.shyNkindguy.bingo.icon.presets.BadgeIcons;
import com.shyNkindguy.bingo.icon.IconCategory;
import com.shyNkindguy.bingo.icon.IconDefinition;
import org.bukkit.Material;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

// Construye en memoria el Resource Pack ligero del HUD (`adaptivebingo-hud.zip`, ~20 KB) sin redistribuir ni un
// solo PNG de Mojang: referencia las texturas `minecraft:item/*` y `minecraft:block/*` que ya tiene el cliente,
// y genera nuestros propios marcos, emblemas, dígitos e íconos especiales (cabezas, escudos, cofres, modo offline).
public final class HudPackBuilder {

    public static final int SLOT_HEIGHT = HudSprites.SLOT_SIZE;     // 18 px
    public static final int ITEM_HEIGHT = IconLoader.HUD_ITEM_HEIGHT; // 14 px
    public static final int ROW_STEP = HudSprites.SLOT_ADVANCE;     // 19 px entre filas y columnas
    public static final int ROW0_SLOT_ASCENT = 14;                  // <= 18 (cumple ascent <= height en 1.21.11)
    public static final int ROW0_ITEM_ASCENT = 12;                  // <= 14 (2 px debajo del borde superior del slot)
    private static final int PUA_START = 0xE000;
    private static final int PUA_END = 0xF8FF;

    public record HudPack(byte[] zipBytes, byte[] sha1, HudGlyphTable glyphs) {
    }

    private HudPackBuilder() {
    }

    public static Set<Material> collectCatalogMaterials(Catalog catalog, List<Achievement> achievements,
                                                        List<SpecialItem> items, List<ItemSet> sets) {
        Set<Material> materials = new LinkedHashSet<>();
        if (catalog != null) {
            for (Task task : catalog.tasks()) {
                addMaterial(materials, TaskIcons.material(task));
                if (task.base() instanceof SetTask set) {
                    for (String key : set.items()) addMaterial(materials, Keys.toMaterial(key));
                }
            }
        }
        if (achievements != null) {
            for (Achievement achievement : achievements) {
                if (achievement.icon() != null) addMaterial(materials, Keys.toMaterial(achievement.icon()));
            }
        }
        if (items != null) {
            for (SpecialItem item : items) addMaterial(materials, Keys.toMaterial(item.material()));
        }
        if (sets != null) {
            for (ItemSet set : sets) {
                for (ItemSet.Piece piece : set.pieces()) addMaterial(materials, Keys.toMaterial(piece.material()));
            }
        }
        return materials;
    }

    private static void addMaterial(Set<Material> set, Material material) {
        if (material != null && material != Material.AIR) set.add(material);
    }

    public static HudPack build(Set<Material> materials) {
        int[] nextCodepoint = {PUA_START};
        Map<Character, Integer> advances = new HashMap<>();
        Map<String, byte[]> customTextures = new LinkedHashMap<>();
        StringBuilder providers = new StringBuilder();

        // 1. Glifos de desplazamiento horizontal exacto (`type: space`)
        Map<Integer, Character> shifts = new LinkedHashMap<>();
        StringBuilder spaceEntries = new StringBuilder();
        for (int step : HudGlyphTable.SHIFT_STEPS) {
            for (int signed : new int[]{step, -step}) {
                char ch = allocate(nextCodepoint);
                shifts.put(signed, ch);
                advances.put(ch, signed);
                if (!spaceEntries.isEmpty()) spaceEntries.append(',');
                spaceEntries.append('"').append(escapeUnicode(ch)).append("\":").append(signed);
            }
        }
        providers.append("{\"type\":\"space\",\"advances\":{").append(spaceEntries).append("}}");

        // 2. Marcos de casilla (18×18)
        Map<HudGlyphTable.SlotKind, char[]> slots = new EnumMap<>(HudGlyphTable.SlotKind.class);
        slots.put(HudGlyphTable.SlotKind.PENDING, registerCustom18("slot_pending", HudSprites.slotPending(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        slots.put(HudGlyphTable.SlotKind.COMPLETED, registerCustom18("slot_completed", HudSprites.slotCompleted(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        slots.put(HudGlyphTable.SlotKind.LOCKED, registerCustom18("slot_locked", HudSprites.slotLocked(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        slots.put(HudGlyphTable.SlotKind.ADVANCEMENT, registerCustom18("slot_advancement", HudSprites.slotAdvancement(false),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        slots.put(HudGlyphTable.SlotKind.ADVANCEMENT_DONE, registerCustom18("slot_advancement_done", HudSprites.slotAdvancement(true),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));

        // 3. Emblemas de tipo y de condición (18×18)
        Map<HudGlyphTable.BadgeKind, char[]> badges = new EnumMap<>(HudGlyphTable.BadgeKind.class);
        badges.put(HudGlyphTable.BadgeKind.KILL, registerCustom18("badge_kill", HudSprites.badgeKill(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        badges.put(HudGlyphTable.BadgeKind.STAT, registerCustom18("badge_stat", HudSprites.badgeStat(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        badges.put(HudGlyphTable.BadgeKind.SET, registerCustom18("badge_set", HudSprites.badgeSet(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));

        Map<HudGlyphTable.CondKind, char[]> conditions = new EnumMap<>(HudGlyphTable.CondKind.class);
        conditions.put(HudGlyphTable.CondKind.NETHER, registerCustom18("cond_nether", HudSprites.condNether(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        conditions.put(HudGlyphTable.CondKind.END, registerCustom18("cond_end", HudSprites.condEnd(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        conditions.put(HudGlyphTable.CondKind.NIGHT, registerCustom18("cond_night", HudSprites.condNight(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        conditions.put(HudGlyphTable.CondKind.DAY, registerCustom18("cond_day", HudSprites.condDay(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        conditions.put(HudGlyphTable.CondKind.DEPTH, registerCustom18("cond_depth", HudSprites.condDepth(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        conditions.put(HudGlyphTable.CondKind.NO_DEATH, registerCustom18("cond_nodeath", HudSprites.condNoDeath(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        conditions.put(HudGlyphTable.CondKind.BIOME, registerCustom18("cond_biome", HudSprites.condBiome(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));

        // 4. Tilde y bloqueo (18×18)
        Map<HudGlyphTable.OverlayKind, char[]> overlays = new EnumMap<>(HudGlyphTable.OverlayKind.class);
        overlays.put(HudGlyphTable.OverlayKind.CHECK, registerCustom18("overlay_check", HudSprites.overlayCheck(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        overlays.put(HudGlyphTable.OverlayKind.LOCKED, registerCustom18("overlay_locked", HudSprites.overlayLocked(),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers));

        // 5. Micro-dígitos 0..9 y '/' (4×18, advance = 5)
        Map<Character, char[]> digits = new LinkedHashMap<>();
        for (char d : "0123456789/".toCharArray()) {
            String name = d == '/' ? "digit_slash" : "digit_" + d;
            digits.put(d, registerCustom18(name, HudSprites.digit(d),
                    HudSprites.DIGIT_ADVANCE, nextCodepoint, advances, customTextures, providers));
        }

        // 6. Ícono comodín (para estadísticas sin material como `jump` o materiales no registrados)
        IconDefinition statIcon = new IconDefinition("fallback_stat", BadgeIcons.STATISTIC, IconCategory.MISC);
        char[] fallbackChars = registerCustom18("item_fallback", HudSprites.fromIconDefinition(statIcon),
                HudSprites.SLOT_ADVANCE, nextCodepoint, advances, customTextures, providers);
        HudGlyphTable.ItemGlyph[] fallbackItem = new HudGlyphTable.ItemGlyph[HudGlyphTable.MAX_ROWS];
        for (int r = 0; r < HudGlyphTable.MAX_ROWS; r++) {
            fallbackItem[r] = new HudGlyphTable.ItemGlyph(fallbackChars[r], 0, HudSprites.SLOT_ADVANCE);
        }

        // 7. Íconos de cada Material del catálogo (hasta llenar la Zona de Uso Privado BMP)
        Map<Material, HudGlyphTable.ItemGlyph[]> itemGlyphs = new LinkedHashMap<>();
        for (Material material : materials) {
            if (material == null || material == Material.AIR) continue;
            if (nextCodepoint[0] + HudGlyphTable.MAX_ROWS > PUA_END) break;

            ClientTextureRef clientRef = IconRegistry.clientTexture(material);
            HudGlyphTable.ItemGlyph[] rows = new HudGlyphTable.ItemGlyph[HudGlyphTable.MAX_ROWS];
            if (clientRef != null) {
                for (int r = 0; r < HudGlyphTable.MAX_ROWS; r++) {
                    char ch = allocate(nextCodepoint);
                    int ascent = ROW0_ITEM_ASCENT - r * ROW_STEP;
                    appendBitmapProvider(providers, clientRef.clientFile(), ITEM_HEIGHT, ascent, ch, clientRef.frames());
                    advances.put(ch, clientRef.advanceAt14());
                    rows[r] = new HudGlyphTable.ItemGlyph(ch, 2, clientRef.advanceAt14());
                }
            } else {
                String name = "item_" + material.name().toLowerCase(Locale.ROOT);
                byte[] png = HudSprites.fromIconDefinition(IconRegistry.iconOrFallback(material));
                char[] chars = registerCustom18(name, png, HudSprites.SLOT_ADVANCE, nextCodepoint, advances,
                        customTextures, providers);
                for (int r = 0; r < HudGlyphTable.MAX_ROWS; r++) {
                    rows[r] = new HudGlyphTable.ItemGlyph(chars[r], 0, HudSprites.SLOT_ADVANCE);
                }
            }
            itemGlyphs.put(material, rows);
        }

        String fontJson = "{\"providers\":[" + providers + "]}";
        String packMcmeta = "{\"pack\":{\"description\":\"AdaptiveBingo HUD\",\"min_format\":65,\"max_format\":99}}";

        byte[] zipBytes = buildZip(packMcmeta, fontJson, customTextures);
        byte[] sha1 = sha1(zipBytes);
        HudGlyphTable table = new HudGlyphTable(shifts, slots, badges, conditions, overlays, digits, itemGlyphs,
                fallbackItem, advances);
        return new HudPack(zipBytes, sha1, table);
    }

    private static char[] registerCustom18(String name, byte[] png, int advance, int[] nextCodepoint,
                                           Map<Character, Integer> advances, Map<String, byte[]> customTextures,
                                           StringBuilder providers) {
        customTextures.put("assets/adaptivebingo/textures/font/" + name + ".png", png);
        String fileRef = "adaptivebingo:font/" + name + ".png";
        char[] chars = new char[HudGlyphTable.MAX_ROWS];
        for (int r = 0; r < HudGlyphTable.MAX_ROWS; r++) {
            char ch = allocate(nextCodepoint);
            int ascent = ROW0_SLOT_ASCENT - r * ROW_STEP;
            appendBitmapProvider(providers, fileRef, SLOT_HEIGHT, ascent, ch, 1);
            advances.put(ch, advance);
            chars[r] = ch;
        }
        return chars;
    }

    private static void appendBitmapProvider(StringBuilder providers, String file, int height, int ascent,
                                             char ch, int frames) {
        providers.append(",{\"type\":\"bitmap\",\"file\":\"").append(file)
                .append("\",\"height\":").append(height)
                .append(",\"ascent\":").append(ascent)
                .append(",\"chars\":[\"").append(escapeUnicode(ch)).append('"');
        // En tiras animadas (p. ej. torch.png de 16×32), las filas extra con \u0000 hacen que el cliente recorte solo
        // el primer cuadro 16×16 sin estirar la tira completa.
        for (int f = 1; f < frames; f++) {
            providers.append(",\"\\u0000\"");
        }
        providers.append("]}");
    }

    private static byte[] buildZip(String packMcmeta, String fontJson, Map<String, byte[]> customTextures) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] transparentBar = HudSprites.transparentBossBar();
            try (ZipOutputStream zip = new ZipOutputStream(out)) {
                writeEntry(zip, "pack.mcmeta", packMcmeta.getBytes(StandardCharsets.UTF_8));
                writeEntry(zip, "assets/adaptivebingo/font/hud.json", fontJson.getBytes(StandardCharsets.UTF_8));
                // Solo ocultamos la barra morada (que usa el HUD); GameBossBar usa amarillo/verde/rojo/azul/blanco.
                writeEntry(zip, "assets/minecraft/textures/gui/sprites/boss_bar/purple_background.png", transparentBar);
                writeEntry(zip, "assets/minecraft/textures/gui/sprites/boss_bar/purple_progress.png", transparentBar);
                for (Map.Entry<String, byte[]> entry : customTextures.entrySet()) {
                    writeEntry(zip, entry.getKey(), entry.getValue());
                }
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo armar adaptivebingo-hud.zip", e);
        }
    }

    private static void writeEntry(ZipOutputStream zip, String path, byte[] data) throws IOException {
        ZipEntry entry = new ZipEntry(path);
        entry.setTime(0L); // determinista: mismo contenido → mismo SHA-1
        zip.putNextEntry(entry);
        zip.write(data);
        zip.closeEntry();
    }

    private static byte[] sha1(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Falta SHA-1 en el JDK", e);
        }
    }

    private static char allocate(int[] next) {
        if (next[0] > PUA_END) throw new IllegalStateException("Se agotó la Zona de Uso Privado del HUD");
        return (char) next[0]++;
    }

    private static String escapeUnicode(char ch) {
        return String.format(Locale.ROOT, "\\u%04x", (int) ch);
    }
}
