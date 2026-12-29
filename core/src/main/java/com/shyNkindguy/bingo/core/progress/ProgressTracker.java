package com.shyNkindguy.bingo.core.progress;

import com.shyNkindguy.bingo.core.card.BingoCard;
import com.shyNkindguy.bingo.core.card.BingoCell;
import com.shyNkindguy.bingo.core.event.EventContext;
import com.shyNkindguy.bingo.core.event.InventoryScanned;
import com.shyNkindguy.bingo.core.event.TaskEvent;
import com.shyNkindguy.bingo.core.task.ConditionalTask;
import com.shyNkindguy.bingo.core.task.SetTask;
import com.shyNkindguy.bingo.core.task.Task;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// Aplica un evento a todas las casillas pendientes (ni completas ni bloqueadas) de la cartilla de un equipo.
public final class ProgressTracker {

    private ProgressTracker() {
    }

    public static ProgressResult apply(BingoCard card, TaskEvent event) {
        return apply(card, event, EventContext.NONE);
    }

    // `context`: dónde estaba el jugador, para las tareas con condiciones.
    public static ProgressResult apply(BingoCard card, TaskEvent event, EventContext context) {
        List<BingoCell> advanced = new ArrayList<>();
        List<Task> completed = new ArrayList<>();

        for (BingoCell[] row : card.getGrid()) {
            for (BingoCell cell : row) {
                if (cell.isCompleted() || cell.isLocked()) continue;

                TaskProgress before = cell.getProgress();
                TaskProgress after = cell.getTask().apply(event, context, before);

                boolean setIconsChanged = false;
                if (cell.getTask().base() instanceof SetTask set && event instanceof InventoryScanned
                        && (!(cell.getTask() instanceof ConditionalTask cond) || cond.condition().test(context))) {
                    Set<String> matched = set.satisfiedBy(event);
                    if (!matched.isEmpty() && matched.size() >= cell.satisfiedItems().size()
                            && !matched.equals(cell.satisfiedItems())) {
                        cell.setSatisfiedItems(matched);
                        setIconsChanged = true;
                    }
                }

                if (after.equals(before)) {
                    if (setIconsChanged) advanced.add(cell);
                    continue;
                }

                cell.setProgress(after);
                advanced.add(cell);
                if (after.isComplete()) completed.add(cell.getTask());
            }
        }
        return advanced.isEmpty() ? ProgressResult.NONE : new ProgressResult(advanced, completed);
    }
}
