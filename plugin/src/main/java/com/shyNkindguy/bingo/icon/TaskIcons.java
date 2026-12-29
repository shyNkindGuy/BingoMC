package com.shyNkindguy.bingo.icon;

import com.shyNkindguy.bingo.adapter.Keys;
import com.shyNkindguy.bingo.core.card.BingoCard;
import com.shyNkindguy.bingo.core.card.BingoCell;
import com.shyNkindguy.bingo.core.task.AdvancementTask;
import com.shyNkindguy.bingo.core.task.ConditionalTask;
import com.shyNkindguy.bingo.core.task.KillTask;
import com.shyNkindguy.bingo.core.task.SetTask;
import com.shyNkindguy.bingo.core.task.StatisticTask;
import com.shyNkindguy.bingo.core.task.Task;
import com.shyNkindguy.bingo.icon.presets.BadgeIcons;
import org.bukkit.Material;
import org.bukkit.advancement.Advancement;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Qué se dibuja en la casilla de cada tarea: el ítem de su ícono (o el del logro; en los conjuntos sin `icono`,
// un carrusel que rota entre los ítems que aún faltan), la marca del tipo (matar, logro, estadística) y si tiene
// condiciones.
public final class TaskIcons {
    private static final IconDefinition KILL = new IconDefinition("marca_matar", BadgeIcons.KILL, IconCategory.MISC);
    private static final IconDefinition ADVANCEMENT =
            new IconDefinition("marca_logro", BadgeIcons.ADVANCEMENT, IconCategory.MISC);
    private static final IconDefinition STATISTIC =
            new IconDefinition("marca_estadistica", BadgeIcons.STATISTIC, IconCategory.MISC);

    private static final Map<String, Material> ADVANCEMENT_ICONS = new HashMap<>();

    private TaskIcons() {
    }

    // El ítem base de la tarea (para menús fijos como /bingo card); null si no hay ninguno.
    public static Material material(Task task) {
        if (task.icon() != null) return Keys.toMaterial(task.icon());
        if (task.base() instanceof AdvancementTask advancement) {
            return ADVANCEMENT_ICONS.computeIfAbsent(advancement.advancement(), TaskIcons::advancementIcon);
        }
        return null;
    }

    // El ítem que toca mostrar ahora en el carrusel visual (mapa o HUD): en los conjuntos sin `icono` fijo,
    // rota entre los ítems que aún faltan por conseguir según `step`.
    public static Material carouselMaterial(BingoCell cell, int step) {
        List<String> pending = cell.pendingSetItems();
        if (!pending.isEmpty()) {
            String key = pending.get(Math.floorMod(step, pending.size()));
            return Keys.toMaterial(key);
        }
        return material(cell.getTask());
    }

    // Si la cartilla tiene al menos una casilla activa cuyo ícono cambia con el carrusel.
    public static boolean rotatesInCarousel(BingoCard card) {
        if (card == null) return false;
        for (BingoCell[] row : card.getGrid()) {
            for (BingoCell cell : row) {
                if (!cell.isCompleted() && !cell.isLocked() && cell.pendingSetItems().size() > 1) {
                    return true;
                }
            }
        }
        return false;
    }

    // El segundo ítem de un conjunto sin `icono`; null si no es conjunto o lleva ícono fijo.
    public static Material secondMaterial(Task task) {
        if (!(task.base() instanceof SetTask set) || set.customIcon() != null) return null;
        return Keys.toMaterial(set.items().get(1));
    }

    public static boolean hasConditions(Task task) {
        return task instanceof ConditionalTask;
    }

    // La marca del tipo de tarea; null para las de ítem y los conjuntos.
    public static IconDefinition badge(Task task) {
        return switch (task.base()) {
            case KillTask kill -> KILL;
            case AdvancementTask advancement -> ADVANCEMENT;
            case StatisticTask statistic -> STATISTIC;
            default -> null;
        };
    }

    private static Material advancementIcon(String key) {
        Advancement advancement = Keys.toAdvancement(key);
        if (advancement == null || advancement.getDisplay() == null) return null;
        return advancement.getDisplay().icon().getType();
    }
}
