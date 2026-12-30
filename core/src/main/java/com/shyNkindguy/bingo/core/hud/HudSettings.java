package com.shyNkindguy.bingo.core.hud;

// Configuración del HUD superior en config.yml: posición por defecto (`hud`), puerto del mini servidor HTTP que
// entrega el Resource Pack automático (`hud_puerto`; 0 = desactivado, solo mapa) y una URL pública opcional
// (`hud_url`, por si el pack se aloja afuera).
public record HudSettings(HudMode defaultMode, int port, String publicUrl) {

    public static final int DEFAULT_PORT = 8765;
    public static final int MAX_PORT = 65_535;
    public static final HudSettings DEFAULT = new HudSettings(HudMode.LEFT, DEFAULT_PORT, null);

    public HudSettings {
        if (defaultMode == null) throw new IllegalArgumentException("Falta el modo de HUD");
        if (port < 0 || port > MAX_PORT) throw new IllegalArgumentException("Puerto de HUD fuera de rango: " + port);
        if (publicUrl != null) {
            publicUrl = publicUrl.trim();
            if (publicUrl.isEmpty()) publicUrl = null;
        }
    }

    public boolean packEnabled() {
        return port > 0 || publicUrl != null;
    }
}
