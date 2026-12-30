package com.shyNkindguy.bingo.core.game;

import com.shyNkindguy.bingo.core.hud.HudSettings;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// Todo config.yml: la configuración base (para /bingo start sin perfil), los perfiles opcionales (`perfiles:`
// demo, clasico, lockout, caos…) y el ajuste del HUD superior híbrido (`hud`, `hud_puerto`, `hud_url`).
public record GameConfig(GameSettings base, Map<String, GameSettings> profiles, HudSettings hud) {

    public static final GameConfig DEFAULT = new GameConfig(GameSettings.DEFAULT, Map.of(), HudSettings.DEFAULT);

    public GameConfig(GameSettings base, Map<String, GameSettings> profiles) {
        this(base, profiles, HudSettings.DEFAULT);
    }

    public GameConfig {
        if (base == null) throw new IllegalArgumentException("Falta la configuración base");
        if (hud == null) throw new IllegalArgumentException("Falta la configuración del HUD");
        Map<String, GameSettings> copy = new LinkedHashMap<>();
        for (Map.Entry<String, GameSettings> entry : profiles.entrySet()) {
            String name = entry.getKey().trim().toLowerCase(Locale.ROOT);
            if (name.isEmpty()) throw new IllegalArgumentException("Nombre de perfil vacío");
            if (entry.getValue() == null) throw new IllegalArgumentException("Falta el perfil " + name);
            copy.put(name, entry.getValue());
        }
        profiles = Collections.unmodifiableMap(copy);
    }

    public Optional<GameSettings> profile(String name) {
        return Optional.ofNullable(profiles.get(name.toLowerCase(Locale.ROOT)));
    }
}
