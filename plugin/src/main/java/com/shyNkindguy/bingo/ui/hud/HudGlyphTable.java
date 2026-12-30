package com.shyNkindguy.bingo.ui.hud;

import org.bukkit.Material;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

// Tabla inmutable de glifos Unicode (Zona de Uso Privado BMP \uE000..\uF8FF) generados en `hud.json`, con el
// avance exacto en píxeles de cada carácter para que la suma total de avances del HUD siempre sea 0.
public final class HudGlyphTable {

    public static final int MAX_ROWS = 7; // cartillas de 3×3 a 7×7
    public static final int[] SHIFT_STEPS = {256, 128, 64, 32, 16, 8, 4, 2, 1};

    public enum SlotKind {
        PENDING, COMPLETED, LOCKED, ADVANCEMENT, ADVANCEMENT_DONE
    }

    public enum BadgeKind {
        KILL, STAT, SET
    }

    public enum CondKind {
        NETHER, END, NIGHT, DAY, DEPTH, NO_DEATH, BIOME
    }

    public enum OverlayKind {
        CHECK, LOCKED
    }

    // leftPad = 2 para texturas 16×16 del cliente dibujadas a height 14; 0 para nuestros PNGs 18×18 ya centrados.
    public record ItemGlyph(char ch, int leftPad, int advance) {
    }

    private final Map<Integer, Character> shifts;
    private final Map<SlotKind, char[]> slots;
    private final Map<BadgeKind, char[]> badges;
    private final Map<CondKind, char[]> conditions;
    private final Map<OverlayKind, char[]> overlays;
    private final Map<Character, char[]> digits;
    private final Map<Material, ItemGlyph[]> items;
    private final ItemGlyph[] fallbackItem;
    private final Map<Character, Integer> advances;

    HudGlyphTable(Map<Integer, Character> shifts,
                  Map<SlotKind, char[]> slots,
                  Map<BadgeKind, char[]> badges,
                  Map<CondKind, char[]> conditions,
                  Map<OverlayKind, char[]> overlays,
                  Map<Character, char[]> digits,
                  Map<Material, ItemGlyph[]> items,
                  ItemGlyph[] fallbackItem,
                  Map<Character, Integer> advances) {
        this.shifts = Collections.unmodifiableMap(new HashMap<>(shifts));
        this.slots = Collections.unmodifiableMap(new EnumMap<>(slots));
        this.badges = Collections.unmodifiableMap(new EnumMap<>(badges));
        this.conditions = Collections.unmodifiableMap(new EnumMap<>(conditions));
        this.overlays = Collections.unmodifiableMap(new EnumMap<>(overlays));
        this.digits = Collections.unmodifiableMap(new HashMap<>(digits));
        this.items = Collections.unmodifiableMap(new HashMap<>(items));
        this.fallbackItem = fallbackItem.clone();
        this.advances = Collections.unmodifiableMap(new HashMap<>(advances));
    }

    public char slot(SlotKind kind, int row) {
        return slots.get(kind)[row];
    }

    public char badge(BadgeKind kind, int row) {
        return badges.get(kind)[row];
    }

    public char condition(CondKind kind, int row) {
        return conditions.get(kind)[row];
    }

    public char overlay(OverlayKind kind, int row) {
        return overlays.get(kind)[row];
    }

    public char digit(char digitChar, int row) {
        return digits.get(digitChar)[row];
    }

    public ItemGlyph item(Material material, int row) {
        ItemGlyph[] byRow = material == null ? null : items.get(material);
        return byRow != null ? byRow[row] : fallbackItem[row];
    }

    public boolean hasItem(Material material) {
        return material != null && items.containsKey(material);
    }

    // Mueve el cursor `delta` píxeles en X usando los glifos `space` (±256..±1) y devuelve el mismo `delta`.
    public int appendShift(StringBuilder out, int delta) {
        int remaining = delta;
        if (remaining > 0) {
            for (int step : SHIFT_STEPS) {
                while (remaining >= step) {
                    out.append(shifts.get(step));
                    remaining -= step;
                }
            }
        } else if (remaining < 0) {
            for (int step : SHIFT_STEPS) {
                while (remaining <= -step) {
                    out.append(shifts.get(-step));
                    remaining += step;
                }
            }
        }
        return delta;
    }

    // Suma el avance exacto en píxeles de una cadena compuesta con esta tabla.
    public int totalAdvance(String composed) {
        int sum = 0;
        for (int i = 0; i < composed.length(); i++) {
            Integer adv = advances.get(composed.charAt(i));
            if (adv == null) throw new IllegalArgumentException("Glifo desconocido: U+" + Integer.toHexString(composed.charAt(i)));
            sum += adv;
        }
        return sum;
    }
}
