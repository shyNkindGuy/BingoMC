package com.shyNkindguy.bingo.core.hud;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

// Cómo quiere ver el jugador su cartilla durante la partida: fija arriba a la izquierda o a la derecha (con el
// Resource Pack del servidor, dejando la mano izquierda libre), en el mapa de la mano izquierda, u oculta.
public enum HudMode {
    LEFT("izquierda", "arriba a la izquierda"),
    RIGHT("derecha", "arriba a la derecha"),
    MAP("mapa", "en el mapa de la mano izquierda"),
    OFF("ocultar", "oculta");

    private static final List<String> KEYS = List.of("izquierda", "derecha", "mapa", "ocultar");

    private final String key;
    private final String description;

    HudMode(String key, String description) {
        this.key = key;
        this.description = description;
    }

    public String key() {
        return key;
    }

    public String description() {
        return description;
    }

    public boolean usesBossBar() {
        return this == LEFT || this == RIGHT;
    }

    public static List<String> keys() {
        return KEYS;
    }

    public static Optional<HudMode> parse(String text) {
        if (text == null) return Optional.empty();
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "izquierda", "izq", "left" -> Optional.of(LEFT);
            case "derecha", "der", "right" -> Optional.of(RIGHT);
            case "mapa", "map" -> Optional.of(MAP);
            case "ocultar", "off", "ninguno", "oculta" -> Optional.of(OFF);
            default -> Optional.empty();
        };
    }
}
