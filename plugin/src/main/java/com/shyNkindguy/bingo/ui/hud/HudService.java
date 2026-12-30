package com.shyNkindguy.bingo.ui.hud;

import com.shyNkindguy.bingo.config.CatalogService;
import com.shyNkindguy.bingo.core.card.BingoCard;
import com.shyNkindguy.bingo.core.hud.HudMode;
import com.shyNkindguy.bingo.core.hud.HudSettings;
import com.shyNkindguy.bingo.game.BingoGame;
import com.shyNkindguy.bingo.ui.BingoMapManager;
import com.shyNkindguy.bingo.ui.Texts;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Coordina el modo visual híbrido de la cartilla por jugador:
// - Si el jugador aceptó y cargó el Resource Pack del servidor y su vista es `izquierda` o `derecha`, muestra la
//   cartilla RGB en su esquina superior mediante una BossBar invisible y le deja la mano izquierda libre.
// - Si no cargó el pack (o eligió `/bingo hud mapa`), le entrega automáticamente el mapa 16×16 en la mano izquierda.
public class HudService {

    private static final UUID PACK_UUID = UUID.nameUUIDFromBytes("adaptivebingo:hud-pack".getBytes(StandardCharsets.UTF_8));
    private static final String EXPORTED_ZIP = "cache/adaptivebingo-hud.zip";

    private final Plugin plugin;
    private final BingoGame game;
    private final CatalogService catalogs;
    private final BingoMapManager mapManager;
    private final HudPackServer packServer;

    private final Map<UUID, String> loginHosts = new HashMap<>();
    private final Map<UUID, HudMode> preferences = new HashMap<>();
    private final Set<UUID> packLoaded = new HashSet<>();
    private final Set<UUID> announced = new HashSet<>();
    private final Map<UUID, BossBar> bars = new HashMap<>();

    private HudPackBuilder.HudPack currentPack;

    public HudService(Plugin plugin, BingoGame game, CatalogService catalogs, BingoMapManager mapManager) {
        this.plugin = plugin;
        this.game = game;
        this.catalogs = catalogs;
        this.mapManager = mapManager;
        this.packServer = new HudPackServer(plugin.getLogger());
    }

    public void reloadAndStart() {
        Set<Material> materials = HudPackBuilder.collectCatalogMaterials(
                catalogs.get(), catalogs.achievements(), catalogs.items(), catalogs.sets());
        currentPack = HudPackBuilder.build(materials);
        packServer.updatePack(currentPack.zipBytes());
        exportPackToDisk(currentPack.zipBytes());

        HudSettings hud = catalogs.gameConfig().hud();
        if (hud.publicUrl() == null) {
            packServer.ensurePort(hud.port());
        } else {
            packServer.stop();
        }
        refreshAll();
    }

    public void shutdown() {
        hideAll();
        packServer.stop();
    }

    public HudMode preferenceOf(Player player) {
        return preferences.getOrDefault(player.getUniqueId(), catalogs.gameConfig().hud().defaultMode());
    }

    public boolean hasPackLoaded(Player player) {
        return packLoaded.contains(player.getUniqueId());
    }

    // Si hoy mismo ve el HUD superior (eligió izquierda/derecha y su cliente ya cargó el Resource Pack).
    public boolean usesHud(Player player) {
        return preferenceOf(player).usesBossBar() && hasPackLoaded(player);
    }

    public boolean wantsMapFallback(Player player) {
        HudMode pref = preferenceOf(player);
        return pref == HudMode.MAP || (pref.usesBossBar() && !hasPackLoaded(player));
    }

    // Guarda el host exacto ("localhost", "192.168.1.50", "play.servidor.com") que usó el jugador al conectarse.
    public void rememberLoginHost(UUID playerId, String rawHostname) {
        String host = cleanHost(rawHostname);
        if (host != null) loginHosts.put(playerId, host);
    }

    static String cleanHost(String rawHostname) {
        if (rawHostname == null) return null;
        int nul = rawHostname.indexOf('\0');
        String trimmed = (nul >= 0 ? rawHostname.substring(0, nul) : rawHostname).trim();
        if (trimmed.isEmpty()) return null;
        if (trimmed.startsWith("[")) {
            int close = trimmed.indexOf(']');
            return close > 0 ? trimmed.substring(0, close + 1) : trimmed;
        }
        int colon = trimmed.lastIndexOf(':');
        return colon > 0 ? trimmed.substring(0, colon) : trimmed;
    }

    public void offerPack(Player player) {
        if (currentPack == null) return;
        String url = resolvePackUrl(player);
        if (url == null) return;
        player.addResourcePack(PACK_UUID, url, currentPack.sha1(), Texts.get("hud.prompt"), false);
    }

    private String resolvePackUrl(Player player) {
        HudSettings hud = catalogs.gameConfig().hud();
        if (hud.publicUrl() != null) return hud.publicUrl();
        int port = packServer.port();
        if (port <= 0) return null;
        String host = loginHosts.get(player.getUniqueId());
        if (host == null || host.isBlank()) host = "127.0.0.1";
        return "http://" + host + ":" + port + HudPackServer.PACK_PATH;
    }

    public void onPackStatus(Player player, UUID id, PlayerResourcePackStatusEvent.Status status) {
        if (id != null && !PACK_UUID.equals(id)) return;
        UUID playerId = player.getUniqueId();
        switch (status) {
            case SUCCESSFULLY_LOADED -> {
                packLoaded.add(playerId);
                HudMode pref = preferenceOf(player);
                if (pref.usesBossBar() && announced.add(playerId)) {
                    player.sendMessage(Texts.get("hud.activo", "modo", pref.description()));
                }
                if (game.inGame() && game.getCard(player) != null) {
                    deliverCard(player);
                }
            }
            case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED -> {
                packLoaded.remove(playerId);
                hide(player);
                if (game.inGame() && game.getCard(player) != null && wantsMapFallback(player)) {
                    mapManager.giveMap(player);
                }
            }
            default -> {
            }
        }
    }

    public void onQuit(Player player) {
        UUID id = player.getUniqueId();
        BossBar bar = bars.remove(id);
        if (bar != null) player.hideBossBar(bar);
        packLoaded.remove(id);
        loginHosts.remove(id);
    }

    // /bingo hud <izquierda|derecha|mapa|ocultar>
    public void setMode(Player player, HudMode mode) {
        preferences.put(player.getUniqueId(), mode);
        player.sendMessage(Texts.get("hud.cambiado", "modo", mode.description()));
        if (mode.usesBossBar() && !hasPackLoaded(player)) {
            player.sendMessage(Texts.get("hud.sin_pack"));
            offerPack(player);
        }
        if (game.inGame() && game.getCard(player) != null) {
            applyMode(player, false);
        }
    }

    // Entrega inicial o al reaparecer: con HUD activo muestra la cartilla arriba y además deja el mapa en la hotbar
    // (mano izquierda libre) para abrir /bingo card con clic derecho; sin pack o en modo `mapa`, va en la offhand.
    public void deliverCard(Player player) {
        applyMode(player, true);
    }

    private void applyMode(Player player, boolean giveInitialMap) {
        if (!game.inGame() || game.getCard(player) == null) {
            hide(player);
            return;
        }
        if (usesHud(player)) {
            if (mapManager.hasMapInOffHand(player)) {
                mapManager.giveMapToInventory(player);
            } else if (giveInitialMap && !mapManager.hasMap(player)) {
                mapManager.giveMapToInventory(player);
            }
            refresh(player);
        } else {
            hide(player);
            if (wantsMapFallback(player)) {
                mapManager.giveMap(player);
            } else {
                mapManager.removeMap(player);
            }
        }
    }

    public void refresh(Player player) {
        if (!game.inGame() || !usesHud(player) || currentPack == null) {
            hide(player);
            return;
        }
        BingoCard card = game.getCard(player);
        if (card == null) {
            hide(player);
            return;
        }
        Component rendered = HudComposer.composeComponent(
                card, preferenceOf(player), game.carouselStep(), currentPack.glyphs());
        BossBar bar = bars.get(player.getUniqueId());
        if (bar == null) {
            bar = BossBar.bossBar(rendered, 0.0f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
            bars.put(player.getUniqueId(), bar);
            player.showBossBar(bar);
        } else {
            bar.name(rendered);
        }
    }

    public void refreshAll() {
        if (!game.inGame()) {
            hideAll();
            return;
        }
        for (Player player : game.playersInGame()) {
            if (usesHud(player)) refresh(player);
        }
    }

    public void hide(Player player) {
        BossBar bar = bars.remove(player.getUniqueId());
        if (bar != null) player.hideBossBar(bar);
    }

    public void hideAll() {
        for (Map.Entry<UUID, BossBar> entry : bars.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) player.hideBossBar(entry.getValue());
        }
        bars.clear();
    }

    private void exportPackToDisk(byte[] bytes) {
        try {
            Path target = plugin.getDataFolder().toPath().resolve(EXPORTED_ZIP);
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException e) {
            plugin.getLogger().warning("No se pudo guardar " + EXPORTED_ZIP + ": " + e.getMessage());
        }
    }
}
