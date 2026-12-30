package com.shyNkindguy.bingo.ui.hud;

import com.shyNkindguy.bingo.core.card.BingoCard;
import com.shyNkindguy.bingo.core.catalog.Catalog;
import com.shyNkindguy.bingo.core.catalog.CatalogLoader;
import com.shyNkindguy.bingo.core.condition.AllOf;
import com.shyNkindguy.bingo.core.condition.BelowY;
import com.shyNkindguy.bingo.core.condition.InBiome;
import com.shyNkindguy.bingo.core.condition.InDimension;
import com.shyNkindguy.bingo.core.condition.NoDeath;
import com.shyNkindguy.bingo.core.condition.TimeOfDay;
import com.shyNkindguy.bingo.core.card.BingoCell;
import com.shyNkindguy.bingo.core.event.InventoryScanned;
import com.shyNkindguy.bingo.core.hud.HudMode;
import com.shyNkindguy.bingo.core.progress.ProgressTracker;
import com.shyNkindguy.bingo.core.task.AdvancementTask;
import com.shyNkindguy.bingo.core.task.ConditionalTask;
import com.shyNkindguy.bingo.core.task.ItemTask;
import com.shyNkindguy.bingo.core.task.KillTask;
import com.shyNkindguy.bingo.core.task.SetTask;
import com.shyNkindguy.bingo.core.task.StatisticTask;
import com.shyNkindguy.bingo.core.task.Task;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudPackAndComposerTest {

    private static final Pattern HEIGHT_ASCENT = Pattern.compile("\"height\"\\s*:\\s*(-?\\d+)\\s*,\\s*\"ascent\"\\s*:\\s*(-?\\d+)");

    @Test
    void construyeUnResourcePackDeterministaValidoPara12111SinTexturasDeMojang() throws IOException {
        Catalog catalog = CatalogLoader.defaults();
        Set<Material> materials = HudPackBuilder.collectCatalogMaterials(
                catalog,
                CatalogLoader.defaultAchievements(catalog),
                CatalogLoader.defaultItems(),
                CatalogLoader.defaultSets());
        assertFalse(materials.isEmpty());

        HudPackBuilder.HudPack packA = HudPackBuilder.build(materials);
        HudPackBuilder.HudPack packB = HudPackBuilder.build(materials);
        assertEquals(20, packA.sha1().length);
        assertArrayEquals(packA.sha1(), packB.sha1());
        assertArrayEquals(packA.zipBytes(), packB.zipBytes());

        Map<String, byte[]> entries = unzip(packA.zipBytes());
        assertTrue(entries.containsKey("pack.mcmeta"));
        assertTrue(entries.containsKey("assets/adaptivebingo/font/hud.json"));
        assertTrue(entries.containsKey("assets/minecraft/textures/gui/sprites/boss_bar/purple_background.png"));
        assertTrue(entries.containsKey("assets/minecraft/textures/gui/sprites/boss_bar/purple_progress.png"));

        // Ningún PNG de ítems ni bloques de Mojang se redistribuye dentro del zip.
        for (String path : entries.keySet()) {
            assertFalse(path.startsWith("assets/minecraft/textures/item/"), "No debe incluir PNGs de Mojang: " + path);
            assertFalse(path.startsWith("assets/minecraft/textures/block/"), "No debe incluir PNGs de Mojang: " + path);
        }

        // En Minecraft 1.21.11 (formato >= 65) pack.mcmeta usa min_format/max_format y NO debe incluir pack_format.
        String mcmeta = new String(entries.get("pack.mcmeta"), StandardCharsets.UTF_8);
        assertTrue(mcmeta.contains("\"min_format\":65"));
        assertFalse(mcmeta.contains("\"pack_format\""));

        // BitmapProvider de 1.21.11 exige ascent <= height en todos los proveedores bitmap.
        String fontJson = new String(entries.get("assets/adaptivebingo/font/hud.json"), StandardCharsets.UTF_8);
        Matcher matcher = HEIGHT_ASCENT.matcher(fontJson);
        int checked = 0;
        while (matcher.find()) {
            int height = Integer.parseInt(matcher.group(1));
            int ascent = Integer.parseInt(matcher.group(2));
            assertTrue(ascent <= height, "ascent (" + ascent + ") supera height (" + height + ")");
            checked++;
        }
        assertTrue(checked > 20);
    }

    @Test
    void componeCartilla5x5ConAvanceExactoCeroSinSombraYCarruselDeConjuntos() {
        Catalog catalog = CatalogLoader.defaults();
        Set<Material> materials = HudPackBuilder.collectCatalogMaterials(
                catalog,
                CatalogLoader.defaultAchievements(catalog),
                CatalogLoader.defaultItems(),
                CatalogLoader.defaultSets());
        materials.addAll(List.of(Material.DIAMOND, Material.EMERALD, Material.IRON_PICKAXE, Material.GOLDEN_APPLE,
                Material.ZOMBIE_HEAD, Material.BLAZE_ROD, Material.SPYGLASS, Material.OAK_LOG, Material.BIRCH_LOG,
                Material.SPRUCE_LOG));
        HudPackBuilder.HudPack pack = HudPackBuilder.build(materials);

        SetTask logs = new SetTask("troncos", "3 troncos",
                List.of("minecraft:oak_log", "minecraft:birch_log", "minecraft:spruce_log"), 3, 1, null);

        List<Task> tasks = new ArrayList<>();
        tasks.add(new ItemTask("diamantes", "16 diamantes", "minecraft:diamond", 16));
        tasks.add(new AdvancementTask("logro", "Edad de piedra", "minecraft:story/mine_stone", "minecraft:iron_pickaxe"));
        tasks.add(new KillTask("zombis", "Matar 5 zombis", "minecraft:zombie", 5, "minecraft:zombie_head"));
        tasks.add(new StatisticTask("saltar", "Saltar 50 veces", "minecraft:jump", null, 50, "minecraft:spyglass"));
        tasks.add(logs);
        tasks.add(new ConditionalTask("cond_vara",
                new ItemTask("vara", "Vara en el Nether", "minecraft:blaze_rod", 1),
                new InDimension(Set.of("minecraft:the_nether"))));
        tasks.add(new ConditionalTask("cond_manzana",
                new ItemTask("manzana", "Manzana de noche", "minecraft:golden_apple", 1),
                new TimeOfDay(true)));
        tasks.add(new ConditionalTask("cond_esmeralda",
                new ItemTask("esmeralda", "Esmeralda profunda", "minecraft:emerald", 1),
                new BelowY(0)));
        tasks.add(new ConditionalTask("cond_sin_morir",
                new ItemTask("sin_morir", "Diamante invicto", "minecraft:diamond", 1),
                new NoDeath()));
        tasks.add(new ConditionalTask("cond_bioma",
                new ItemTask("bioma", "En el desierto", "minecraft:emerald", 1),
                new InBiome(Set.of("minecraft:desert"))));
        tasks.add(new ConditionalTask("cond_doble",
                new ItemTask("doble", "Nether profundo", "minecraft:blaze_rod", 1),
                new AllOf(List.of(new InDimension(Set.of("minecraft:the_nether")), new BelowY(40)))));
        while (tasks.size() < 25) {
            int idx = tasks.size();
            tasks.add(new ItemTask("extra_" + idx, "Extra " + idx, "minecraft:emerald", 1));
        }

        BingoCard card = new BingoCard(tasks, new Random(42));
        // Completar una casilla de logro, otra normal, bloquear una en Lockout y avanzar parcialmente el conjunto (1/3).
        findCell(card, "logro").complete();
        findCell(card, "extra_12").complete();
        findCell(card, "zombis").lock("Equipo Azul");
        ProgressTracker.apply(card, new InventoryScanned(Map.of("minecraft:oak_log", 1)));

        BingoCell logsCell = findCell(card, "troncos");
        assertEquals(1, logsCell.getProgress().current());
        assertEquals(List.of("minecraft:birch_log", "minecraft:spruce_log"), logsCell.pendingSetItems());

        for (HudMode mode : List.of(HudMode.LEFT, HudMode.RIGHT)) {
            for (int step = 0; step < 3; step++) {
                String raw = HudComposer.composeRaw(card, mode, step, pack.glyphs());
                assertEquals(0, pack.glyphs().totalAdvance(raw),
                        "El avance total de la BossBar debe ser 0 px en modo " + mode + " paso " + step);
            }
        }

        String paso0 = HudComposer.composeRaw(card, HudMode.LEFT, 0, pack.glyphs());
        String paso1 = HudComposer.composeRaw(card, HudMode.LEFT, 1, pack.glyphs());
        assertNotEquals(paso0, paso1, "El carrusel debe alternar entre los ítems pendientes del conjunto");

        Component component = HudComposer.composeComponent(card, HudMode.LEFT, 0, pack.glyphs());
        assertEquals(HudComposer.FONT_KEY, component.font());
        assertEquals(ShadowColor.none(), component.shadowColor());

        // Cartilla 3×3 (escala LARGE 27×27) y 4×4 (`media`, escala NORMAL 18×18) también mantienen avance neto 0 px.
        BingoCard card3x3 = new BingoCard(catalog.generate("rapida", new Random(7), t -> true), new Random(7));
        BingoCard card4x4 = new BingoCard(catalog.generate("media", new Random(11), t -> true), new Random(11));
        assertEquals(3, card3x3.getSize());
        assertEquals(4, card4x4.getSize());
        assertEquals(HudGlyphTable.Scale.LARGE, HudGlyphTable.Scale.forCardSize(3));
        assertEquals(HudGlyphTable.Scale.NORMAL, HudGlyphTable.Scale.forCardSize(4));
        for (HudMode mode : List.of(HudMode.LEFT, HudMode.RIGHT)) {
            assertEquals(0, pack.glyphs().totalAdvance(HudComposer.composeRaw(card3x3, mode, 0, pack.glyphs())));
            assertEquals(0, pack.glyphs().totalAdvance(HudComposer.composeRaw(card4x4, mode, 0, pack.glyphs())));
        }
    }

    private static BingoCell findCell(BingoCard card, String taskId) {
        for (BingoCell[] row : card.getGrid()) {
            for (BingoCell cell : row) {
                if (cell.getTask().id().equals(taskId)) return cell;
            }
        }
        assertNotNull(null, "No se encontró la casilla " + taskId);
        return null;
    }

    @Test
    void limpiaHostnamesDeLoginConPuertoBungeeEIpv6() {
        assertEquals("localhost", HudService.cleanHost("localhost:25565"));
        assertEquals("play.ejemplo.com", HudService.cleanHost("play.ejemplo.com:25565"));
        assertEquals("play.ejemplo.com", HudService.cleanHost("play.ejemplo.com\u0000127.0.0.1\u0000abcd:25565"));
        assertEquals("[::1]", HudService.cleanHost("[::1]:25565"));
        assertNull(HudService.cleanHost("   "));
        assertNull(HudService.cleanHost(null));
    }

    @Test
    void servidorHttpSirveElZipEnMemoriaYCierraElPuerto() throws Exception {
        int port;
        try (ServerSocket probe = new ServerSocket(0)) {
            port = probe.getLocalPort();
        }
        byte[] payload = "PK-prueba-adaptivebingo".getBytes(StandardCharsets.UTF_8);
        HudPackServer server = new HudPackServer(Logger.getLogger("HudPackServerTest"));
        server.updatePack(payload);
        try {
            assertTrue(server.ensurePort(port));
            assertEquals(port, server.port());

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest get = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + HudPackServer.PACK_PATH))
                    .GET().build();
            HttpResponse<byte[]> response = client.send(get, HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, response.statusCode());
            assertArrayEquals(payload, response.body());
        } finally {
            server.stop();
        }
        assertEquals(0, server.port());
    }

    private static Map<String, byte[]> unzip(byte[] zipBytes) throws IOException {
        Map<String, byte[]> files = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                files.put(entry.getName(), zip.readAllBytes());
            }
        }
        return files;
    }
}
