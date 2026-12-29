package com.shyNkindguy.bingo.core.game;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// Todo config.yml: la configuración base (para /bingo start sin perfil) y los perfiles opcionales
// (`perfiles:` demo, clasico, lockout, caos…), donde cada uno parte de la base y cambia solo lo que declara.
public record GameConfig(GameSettings base, Map<String, GameSettings> profiles) {

    public static final GameConfig DEFAULT = new GameConfig(GameSettings.DEFAULT, Map.of());

    public GameConfig {
        if (base == null) throw new IllegalArgumentException("Falta la configuración base");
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
