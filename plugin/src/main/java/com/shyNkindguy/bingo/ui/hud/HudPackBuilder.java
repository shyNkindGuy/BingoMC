package com.shyNkindguy.bingo.ui.hud;

import com.shyNkindguy.bingo.adapter.Keys;
import com.shyNkindguy.bingo.core.achievement.Achievement;
import com.shyNkindguy.bingo.core.catalog.Catalog;
import com.shyNkindguy.bingo.core.item.SpecialItem;
import com.shyNkindguy.bingo.core.status.ItemSet;
import com.shyNkindguy.bingo.core.task.SetTask;
import com.shyNkindguy.bingo.core.task.Task;
import com.shyNkindguy.bingo.icon.ClientTextureRef;
import com.shyNkindguy.bingo.icon.IconCategory;
import com.shyNkindguy.bingo.icon.IconDefinition;
import com.shyNkindguy.bingo.icon.IconRegistry;
import com.shyNkindguy.bingo.icon.TaskIcons;
import com.shyNkindguy.bingo.icon.presets.BadgeIcons;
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
// y genera nuestros propios marcos, emblemas, dígitos e íconos especiales (reutilizando los mismos PNG en escala
// NORMAL de 18×18 para 4×4..7×7 y escala LARGE de 27×27 para 3×3).
public final class HudPackBuilder {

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

        // 2. Generar PNGs propios una sola vez (se comparten entre escala NORMAL y LARGE)
        putCustom(customTextures, "slot_pending", HudSprites.slotPending());
        putCustom(customTextures, "slot_completed", HudSprites.slotCompleted());
        putCustom(customTextures, "slot_locked", HudSprites.slotLocked());
        putCustom(customTextures, "slot_advancement", HudSprites.slotAdvancement(false));
        putCustom(customTextures, "slot_advancement_done", HudSprites.slotAdvancement(true));

        putCustom(customTextures, "badge_kill", HudSprites.badgeKill());
        putCustom(customTextures, "badge_stat", HudSprites.badgeStat());
        putCustom(customTextures, "badge_set", HudSprites.badgeSet());

        putCustom(customTextures, "cond_nether", HudSprites.condNether());
        putCustom(customTextures, "cond_end", HudSprites.condEnd());
        putCustom(customTextures, "cond_night", HudSprites.condNight());
        putCustom(customTextures, "cond_day", HudSprites.condDay());
        putCustom(customTextures, "cond_depth", HudSprites.condDepth());
        putCustom(customTextures, "cond_nodeath", HudSprites.condNoDeath());
        putCustom(customTextures, "cond_biome", HudSprites.condBiome());

        putCustom(customTextures, "overlay_check", HudSprites.overlayCheck());
        putCustom(customTextures, "overlay_locked", HudSprites.overlayLocked());

        for (char d : "0123456789/".toCharArray()) {
            putCustom(customTextures, digitName(d), HudSprites.digit(d));
        }

        IconDefinition statIcon = new IconDefinition("fallback_stat", BadgeIcons.STATISTIC, IconCategory.MISC);
        putCustom(customTextures, "item_fallback", HudSprites.fromIconDefinition(statIcon));

        // 3. Registrar glifos para NORMAL (4×4..7×7) y LARGE (3×3)
        Map<HudGlyphTable.Scale, HudGlyphTable.ScaledGlyphs> byScale = new EnumMap<>(HudGlyphTable.Scale.class);
        for (HudGlyphTable.Scale scale : HudGlyphTable.Scale.values()) {
            byScale.put(scale, buildScale(scale, materials, nextCodepoint, advances, customTextures, providers));
        }

        String fontJson = "{\"providers\":[" + providers + "]}";
        String packMcmeta = "{\"pack\":{\"description\":\"AdaptiveBingo HUD\",\"min_format\":65,\"max_format\":99}}";

        byte[] zipBytes = buildZip(packMcmeta, fontJson, customTextures);
        byte[] sha1 = sha1(zipBytes);
        HudGlyphTable table = new HudGlyphTable(shifts, byScale, advances);
        return new HudPack(zipBytes, sha1, table);
    }

    private static HudGlyphTable.ScaledGlyphs buildScale(HudGlyphTable.Scale scale,
                                                         Set<Material> materials,
                                                         int[] nextCodepoint,
                                                         Map<Character, Integer> advances,
                                                         Map<String, byte[]> customTextures,
                                                         StringBuilder providers) {
        Map<HudGlyphTable.SlotKind, char[]> slots = new EnumMap<>(HudGlyphTable.SlotKind.class);
        slots.put(HudGlyphTable.SlotKind.PENDING, registerCustom("slot_pending", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        slots.put(HudGlyphTable.SlotKind.COMPLETED, registerCustom("slot_completed", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        slots.put(HudGlyphTable.SlotKind.LOCKED, registerCustom("slot_locked", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        slots.put(HudGlyphTable.SlotKind.ADVANCEMENT, registerCustom("slot_advancement", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        slots.put(HudGlyphTable.SlotKind.ADVANCEMENT_DONE, registerCustom("slot_advancement_done", scale, scale.slotAdvance(), nextCodepoint, advances, providers));

        Map<HudGlyphTable.BadgeKind, char[]> badges = new EnumMap<>(HudGlyphTable.BadgeKind.class);
        badges.put(HudGlyphTable.BadgeKind.KILL, registerCustom("badge_kill", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        badges.put(HudGlyphTable.BadgeKind.STAT, registerCustom("badge_stat", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        badges.put(HudGlyphTable.BadgeKind.SET, registerCustom("badge_set", scale, scale.slotAdvance(), nextCodepoint, advances, providers));

        Map<HudGlyphTable.CondKind, char[]> conditions = new EnumMap<>(HudGlyphTable.CondKind.class);
        conditions.put(HudGlyphTable.CondKind.NETHER, registerCustom("cond_nether", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        conditions.put(HudGlyphTable.CondKind.END, registerCustom("cond_end", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        conditions.put(HudGlyphTable.CondKind.NIGHT, registerCustom("cond_night", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        conditions.put(HudGlyphTable.CondKind.DAY, registerCustom("cond_day", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        conditions.put(HudGlyphTable.CondKind.DEPTH, registerCustom("cond_depth", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        conditions.put(HudGlyphTable.CondKind.NO_DEATH, registerCustom("cond_nodeath", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        conditions.put(HudGlyphTable.CondKind.BIOME, registerCustom("cond_biome", scale, scale.slotAdvance(), nextCodepoint, advances, providers));

        Map<HudGlyphTable.OverlayKind, char[]> overlays = new EnumMap<>(HudGlyphTable.OverlayKind.class);
        overlays.put(HudGlyphTable.OverlayKind.CHECK, registerCustom("overlay_check", scale, scale.slotAdvance(), nextCodepoint, advances, providers));
        overlays.put(HudGlyphTable.OverlayKind.LOCKED, registerCustom("overlay_locked", scale, scale.slotAdvance(), nextCodepoint, advances, providers));

        Map<Character, char[]> digits = new LinkedHashMap<>();
        for (char d : "0123456789/".toCharArray()) {
            digits.put(d, registerCustom(digitName(d), scale, scale.digitAdvance(), nextCodepoint, advances, providers));
        }

        char[] fallbackChars = registerCustom("item_fallback", scale, scale.slotAdvance(), nextCodepoint, advances, providers);
        HudGlyphTable.ItemGlyph[] fallbackItem = new HudGlyphTable.ItemGlyph[scale.maxRows()];
        for (int r = 0; r < scale.maxRows(); r++) {
            fallbackItem[r] = new HudGlyphTable.ItemGlyph(fallbackChars[r], 0, scale.slotAdvance());
        }

        Map<Material, HudGlyphTable.ItemGlyph[]> itemGlyphs = new LinkedHashMap<>();
        for (Material material : materials) {
            if (material == null || material == Material.AIR) continue;
            if (nextCodepoint[0] + scale.maxRows() > PUA_END) break;

            ClientTextureRef clientRef = IconRegistry.clientTexture(material);
            HudGlyphTable.ItemGlyph[] rows = new HudGlyphTable.ItemGlyph[scale.maxRows()];
            if (clientRef != null) {
                int itemAdvance = clientRef.advanceAt(scale.itemHeight());
                for (int r = 0; r < scale.maxRows(); r++) {
                    char ch = allocate(nextCodepoint);
                    int ascent = scale.row0ItemAscent() - r * scale.slotAdvance();
                    appendBitmapProvider(providers, clientRef.clientFile(), scale.itemHeight(), ascent, ch, clientRef.frames());
                    advances.put(ch, itemAdvance);
                    rows[r] = new HudGlyphTable.ItemGlyph(ch, scale.itemLeftPad(), itemAdvance);
                }
            } else {
                String name = "item_" + material.name().toLowerCase(Locale.ROOT);
                String path = "assets/adaptivebingo/textures/font/" + name + ".png";
                customTextures.computeIfAbsent(path, k -> HudSprites.fromIconDefinition(IconRegistry.iconOrFallback(material)));
                char[] chars = registerCustom(name, scale, scale.slotAdvance(), nextCodepoint, advances, providers);
                for (int r = 0; r < scale.maxRows(); r++) {
                    rows[r] = new HudGlyphTable.ItemGlyph(chars[r], 0, scale.slotAdvance());
                }
            }
            itemGlyphs.put(material, rows);
        }

        return new HudGlyphTable.ScaledGlyphs(slots, badges, conditions, overlays, digits, itemGlyphs, fallbackItem);
    }

    private static void putCustom(Map<String, byte[]> customTextures, String name, byte[] png) {
        customTextures.put("assets/adaptivebingo/textures/font/" + name + ".png", png);
    }

    private static String digitName(char d) {
        return d == '/' ? "digit_slash" : "digit_" + d;
    }

    private static char[] registerCustom(String name, HudGlyphTable.Scale scale, int advance,
                                         int[] nextCodepoint, Map<Character, Integer> advances,
                                         StringBuilder providers) {
        String fileRef = "adaptivebingo:font/" + name + ".png";
        char[] chars = new char[scale.maxRows()];
        for (int r = 0; r < scale.maxRows(); r++) {
            char ch = allocate(nextCodepoint);
            int ascent = scale.row0SlotAscent() - r * scale.slotAdvance();
            appendBitmapProvider(providers, fileRef, scale.slotSize(), ascent, ch, 1);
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
