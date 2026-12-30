package com.shyNkindguy.bingo.ui.hud;

import com.shyNkindguy.bingo.core.card.BingoCard;
import com.shyNkindguy.bingo.core.card.BingoCell;
import com.shyNkindguy.bingo.core.condition.AllOf;
import com.shyNkindguy.bingo.core.condition.AnyOf;
import com.shyNkindguy.bingo.core.condition.BelowY;
import com.shyNkindguy.bingo.core.condition.Condition;
import com.shyNkindguy.bingo.core.condition.InBiome;
import com.shyNkindguy.bingo.core.condition.InDimension;
import com.shyNkindguy.bingo.core.condition.NoDeath;
import com.shyNkindguy.bingo.core.condition.TimeOfDay;
import com.shyNkindguy.bingo.core.hud.HudMode;
import com.shyNkindguy.bingo.core.progress.TaskProgress;
import com.shyNkindguy.bingo.core.task.AdvancementTask;
import com.shyNkindguy.bingo.core.task.ConditionalTask;
import com.shyNkindguy.bingo.core.task.KillTask;
import com.shyNkindguy.bingo.core.task.SetTask;
import com.shyNkindguy.bingo.core.task.StatisticTask;
import com.shyNkindguy.bingo.core.task.Task;
import com.shyNkindguy.bingo.icon.TaskIcons;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Material;

// Compone la cadena de glifos (con avance total exactamente 0 px) y el Component de Adventure (sin sombra de texto)
// que dibuja la cartilla N×N en la esquina superior izquierda o derecha, incluyendo marcos de logro, emblemas de
// condición, tilde/bloqueo, micro-contadores ("1/3") y el carrusel animado de conjuntos.
public final class HudComposer {

    public static final Key FONT_KEY = Key.key("adaptivebingo", "hud");
    // Desplazamiento desde el centro de la pantalla (entra entero incluso en 720p o GUI Scale 4 de 480 px de ancho).
    private static final int EDGE_OFFSET = 205;
    private static final int DIGIT_STEP = HudSprites.DIGIT_WIDTH; // 4 px netos por carácter (advance 5 - kerning 1)

    private HudComposer() {
    }

    public static Component composeComponent(BingoCard card, HudMode mode, int carouselStep, HudGlyphTable glyphs) {
        String raw = composeRaw(card, mode, carouselStep, glyphs);
        return Component.text(raw)
                .font(FONT_KEY)
                .color(NamedTextColor.WHITE)
                .shadowColor(ShadowColor.none());
    }

    public static String composeRaw(BingoCard card, HudMode mode, int carouselStep, HudGlyphTable glyphs) {
        int size = Math.min(card.getSize(), HudGlyphTable.MAX_ROWS);
        int gridWidth = size * HudSprites.SLOT_ADVANCE - 1;
        int startX = mode == HudMode.RIGHT ? (EDGE_OFFSET - gridWidth) : -EDGE_OFFSET;

        StringBuilder out = new StringBuilder(size * size * 16);
        int cursor = 0;
        cursor += glyphs.appendShift(out, startX);

        BingoCell[][] grid = card.getGrid();
        for (int r = 0; r < size; r++) {
            int rowStart = cursor;
            for (int c = 0; c < size; c++) {
                BingoCell cell = grid[r][c];
                Task task = cell.getTask();
                Task base = task.base();

                // Capa 1: Marco de la casilla (18×18, advance 19)
                HudGlyphTable.SlotKind slotKind = slotKindOf(cell, base);
                out.append(glyphs.slot(slotKind, r));
                cursor += HudSprites.SLOT_ADVANCE;
                cursor += glyphs.appendShift(out, -HudSprites.SLOT_ADVANCE);

                // Capa 2: Ícono del ítem/logro/carrusel de conjunto
                Material material = TaskIcons.carouselMaterial(cell, carouselStep);
                HudGlyphTable.ItemGlyph itemGlyph = glyphs.item(material, r);
                if (itemGlyph.leftPad() != 0) cursor += glyphs.appendShift(out, itemGlyph.leftPad());
                out.append(itemGlyph.ch());
                cursor += itemGlyph.advance();
                cursor += glyphs.appendShift(out, -(itemGlyph.leftPad() + itemGlyph.advance()));

                // Capa 3: Emblemas de tipo (matar, estadística, conjunto) y de condición
                if (!cell.isCompleted()) {
                    HudGlyphTable.BadgeKind badge = badgeOf(base);
                    if (badge != null) {
                        out.append(glyphs.badge(badge, r));
                        cursor += HudSprites.SLOT_ADVANCE;
                        cursor += glyphs.appendShift(out, -HudSprites.SLOT_ADVANCE);
                    }
                    if (task instanceof ConditionalTask conditional) {
                        HudGlyphTable.CondKind cond = conditionEmblem(conditional.condition());
                        out.append(glyphs.condition(cond, r));
                        cursor += HudSprites.SLOT_ADVANCE;
                        cursor += glyphs.appendShift(out, -HudSprites.SLOT_ADVANCE);
                    }
                }

                // Capa 4: Tilde de completada, cruz de lockout o micro-contador ("1/3", "16")
                if (cell.isCompleted()) {
                    out.append(glyphs.overlay(HudGlyphTable.OverlayKind.CHECK, r));
                    cursor += HudSprites.SLOT_ADVANCE;
                    cursor += glyphs.appendShift(out, -HudSprites.SLOT_ADVANCE);
                } else if (cell.isLocked()) {
                    out.append(glyphs.overlay(HudGlyphTable.OverlayKind.LOCKED, r));
                    cursor += HudSprites.SLOT_ADVANCE;
                    cursor += glyphs.appendShift(out, -HudSprites.SLOT_ADVANCE);
                } else {
                    String counter = counterFor(cell, base);
                    if (counter != null) {
                        int textWidth = counter.length() * DIGIT_STEP;
                        int padLeft = Math.max(1, HudSprites.SLOT_SIZE - 1 - textWidth);
                        cursor += glyphs.appendShift(out, padLeft);
                        int printed = 0;
                        for (int i = 0; i < counter.length(); i++) {
                            out.append(glyphs.digit(counter.charAt(i), r));
                            printed += HudSprites.DIGIT_ADVANCE;
                            if (i + 1 < counter.length()) {
                                printed += glyphs.appendShift(out, -1);
                            }
                        }
                        cursor += printed;
                        cursor += glyphs.appendShift(out, -(padLeft + printed));
                    }
                }

                // Avanzar a la siguiente columna
                cursor += glyphs.appendShift(out, HudSprites.SLOT_ADVANCE);
            }
            // Volver al borde izquierdo de la grilla para la fila siguiente
            cursor += glyphs.appendShift(out, rowStart - cursor);
        }

        // Volver a X = 0 para que totalAdvance sea exactamente 0 y Minecraft ancle desde el centro exacto
        glyphs.appendShift(out, -cursor);
        return out.toString();
    }

    private static HudGlyphTable.SlotKind slotKindOf(BingoCell cell, Task base) {
        if (cell.isLocked()) return HudGlyphTable.SlotKind.LOCKED;
        if (base instanceof AdvancementTask) {
            return cell.isCompleted() ? HudGlyphTable.SlotKind.ADVANCEMENT_DONE : HudGlyphTable.SlotKind.ADVANCEMENT;
        }
        return cell.isCompleted() ? HudGlyphTable.SlotKind.COMPLETED : HudGlyphTable.SlotKind.PENDING;
    }

    private static HudGlyphTable.BadgeKind badgeOf(Task base) {
        if (base instanceof KillTask) return HudGlyphTable.BadgeKind.KILL;
        if (base instanceof StatisticTask) return HudGlyphTable.BadgeKind.STAT;
        if (base instanceof SetTask) return HudGlyphTable.BadgeKind.SET;
        return null;
    }

    static HudGlyphTable.CondKind conditionEmblem(Condition condition) {
        if (condition instanceof InDimension dim) {
            String key = dim.key();
            return key.contains("the_end") ? HudGlyphTable.CondKind.END : HudGlyphTable.CondKind.NETHER;
        }
        if (condition instanceof TimeOfDay time) {
            return time.key().contains("night") ? HudGlyphTable.CondKind.NIGHT : HudGlyphTable.CondKind.DAY;
        }
        if (condition instanceof BelowY) return HudGlyphTable.CondKind.DEPTH;
        if (condition instanceof NoDeath) return HudGlyphTable.CondKind.NO_DEATH;
        if (condition instanceof InBiome) return HudGlyphTable.CondKind.BIOME;
        if (condition instanceof AllOf all && !all.conditions().isEmpty()) {
            return conditionEmblem(all.conditions().get(0));
        }
        if (condition instanceof AnyOf any && !any.conditions().isEmpty()) {
            return conditionEmblem(any.conditions().get(0));
        }
        return HudGlyphTable.CondKind.BIOME;
    }

    static String counterFor(BingoCell cell, Task base) {
        TaskProgress progress = cell.getProgress();
        boolean isSet = base instanceof SetTask;
        if (!isSet && progress.target() <= 1) return null;
        if (isSet || progress.current() > 0) {
            String fraction = progress.current() + "/" + progress.target();
            if (fraction.length() <= 4) return fraction; // 4 × 4 = 16 px <= 17 px disponibles en el slot
        }
        return String.valueOf(progress.target());
    }
}
