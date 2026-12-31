package com.shyNkindguy.bingo.core.catalog;

import com.shyNkindguy.bingo.core.game.GameSettings;
import com.shyNkindguy.bingo.core.game.ChaosRules;
import com.shyNkindguy.bingo.core.game.EndRules;
import com.shyNkindguy.bingo.core.game.StartRules;
import com.shyNkindguy.bingo.core.win.WinMode;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsParserTest {

    private static final Catalog CATALOGO = CatalogLoader.defaults();

    private static GameSettings config(String texto) {
        Object yaml = new Yaml(new SafeConstructor(new LoaderOptions())).load(texto);
        return CatalogParser.parseSettings("config.yml", yaml, CATALOGO);
    }

    private static String error(String texto) {
        return assertThrows(CatalogException.class, () -> config(texto)).getMessage();
    }

    @Test
    void leeTodasLasClaves() {
        assertEquals(new GameSettings("rapida", 5, 30, false, 123L, new WinMode.Lines(2), StartRules.DEFAULT, EndRules.DEFAULT, ChaosRules.DEFAULT),
                config("cartilla: rapida\ncuenta_regresiva: 5\nduracion: 30\npvp: false\nsemilla: 123\nmodo: 2 lineas"));
    }

    @Test
    void loQueFaltaQuedaPorDefecto() {
        assertEquals(GameSettings.DEFAULT, config(""));
        assertEquals(GameSettings.DEFAULT, config("# todo comentado"));
        assertEquals(GameSettings.DEFAULT.withSeed(9_000_000_000L), config("semilla: 9000000000"));
        assertEquals(0, config("duracion: 0").durationMinutes());
        assertEquals(false, config("pvp: no").pvp());
        assertEquals(new WinMode.Lockout(), config("modo: Lockout").mode());
        assertEquals(new WinMode.Blackout(), config("modo: carta_llena").mode());
    }

    @Test
    void errores() {
        assertTrue(error("cartilla: gigante").contains("no existe la cartilla gigante en cards.yml (hay: normal, media, rapida)"));
        assertTrue(error("cuenta_regresiva: 90").contains("como mucho 60 segundos"));
        assertTrue(error("duracion: -5").contains("no puede ser negativo"));
        assertTrue(error("pvp: quizas").contains("true o false"));
        assertTrue(error("semilla: abc").contains("número entero"));
        assertTrue(error("duración: 20").contains("no conozco \"duración\""));
        assertTrue(error("modo: volar").contains("no es un modo"));
        assertTrue(error("modo: tiempo\nduracion: 0").contains("hace falta una duracion"));
        assertTrue(error("cartilla: rapida\nmodo: 9 lineas").contains("una cartilla de 3×3 tiene 8 líneas"));
        assertTrue(error("cartilla: rapida\nmodo: 10 casillas").contains("tiene 9 casillas"));
    }

    @Test
    void reglasDeInicio() {
        StartRules inicio = config("dispersion: 300\nborde: 1000\nlimpiar_inventario: true\n"
                + "kit:\n  - { item: bread, cantidad: 8 }\n  - { item: minecraft:stone_pickaxe }").start();
        assertEquals(new StartRules(300, 1000, true, java.util.List.of(
                new StartRules.KitItem("minecraft:bread", 8), new StartRules.KitItem("minecraft:stone_pickaxe", 1)),
                java.util.List.of()), inicio);

        assertTrue(error("dispersion: 600\nborde: 1000").contains("menor que 500"));
        assertTrue(error("borde: 10").contains("de 16"));
        assertTrue(error("kit:\n  - { item: bread, cantidad: 0 }").contains("mayor que 0"));
        assertTrue(error("kit:\n  - { cantidad: 2 }").contains("falta item"));
        assertTrue(error("kit:\n  - { item: bread, nombre: Pan }").contains("no conozco \"nombre\""));
    }

    @Test
    void reglasDeFin() {
        assertEquals(new EndRules(true, true, 30),
                config("volver_al_terminar: true\nlimpiar_al_terminar: true\nespera_final: 30").end());
        assertTrue(error("espera_final: 500").contains("como mucho 120"));
    }

    @Test
    void elConfigPorDefectoDelJarSeLee() {
        assertEquals(GameSettings.DEFAULT, CatalogLoader.defaultSettings(CATALOGO));
        var completo = CatalogLoader.defaultConfig(CATALOGO);
        assertEquals(java.util.Set.of("demo", "clasico", "lockout", "caos"), completo.profiles().keySet());
        assertEquals("rapida", completo.profile("demo").orElseThrow().card());
        assertTrue(completo.profile("demo").orElseThrow().start().clearInventory());
        assertEquals(new WinMode.Lockout(), completo.profile("lockout").orElseThrow().mode());
    }

    @Test
    void perfilesHeredanDeLaBaseYValidanNombres() {
        var leido = CatalogParser.parseConfig("config.yml", new Yaml(new SafeConstructor(new LoaderOptions())).load(
                "cuenta_regresiva: 5\npvp: false\nestados: [sin_hambre]\n"
                        + "perfiles:\n"
                        + "  torneo:\n"
                        + "    modo: lockout\n"
                        + "    dispersion: 200\n"
                        + "    borde: 2000\n"), CATALOGO);
        GameSettings torneo = leido.profile("TORNEO").orElseThrow();
        assertEquals(5, torneo.countdownSeconds());
        assertEquals(false, torneo.pvp());
        assertEquals(new WinMode.Lockout(), torneo.mode());
        assertEquals(200, torneo.start().scatterRadius());
        assertEquals(java.util.List.of(com.shyNkindguy.bingo.core.status.PlayerStatus.parse("sin_hambre")),
                torneo.start().statuses());

        assertTrue(error("perfiles:\n  normal:\n    duracion: 10").contains("ya existe una cartilla con ese nombre"));
        assertTrue(error("perfiles:\n  \"123\":\n    duracion: 10").contains("no ser solo números"));
        assertTrue(error("perfiles:\n  demo:\n    perfiles: {}").contains("no conozco \"perfiles\""));
        assertTrue(error("perfiles:\n  demo:\n    dispersion: 600\n    borde: 1000").contains("menor que 500"));
    }

    @Test
    void modoCaos() {
        assertEquals(new ChaosRules(5), config("caos: 5").chaos());
        assertEquals(ChaosRules.DEFAULT, config("caos: 0").chaos());
        assertEquals("config.yml: caos: como mucho 60 minutos (vino 90)", error("caos: 90"));
    }

    @Test
    void estadosParaTodos() {
        assertEquals(java.util.List.of(com.shyNkindguy.bingo.core.status.PlayerStatus.parse("vision_nocturna"),
                com.shyNkindguy.bingo.core.status.PlayerStatus.parse("velocidad 2")),
                config("estados: [vision_nocturna, \"velocidad 2\"]").start().statuses());
        assertEquals(java.util.List.of(), config("estados: []").start().statuses());
        assertTrue(error("estados: [volar]").startsWith("config.yml: estados 1: \"volar\" no es un estado"));
        assertEquals("config.yml: estados: tiene que ser una lista ([velocidad, vision_nocturna])", error("estados: velocidad"));
    }

    @Test
    void configuracionDelHudYValidaciones() {
        var porDefecto = CatalogLoader.defaultConfig(CATALOGO).hud();
        assertEquals(com.shyNkindguy.bingo.core.hud.HudMode.LEFT, porDefecto.defaultMode());
        assertEquals(8765, porDefecto.port());
        assertEquals(null, porDefecto.publicUrl());

        var personalizado = CatalogParser.parseConfig("config.yml",
                new Yaml(new SafeConstructor(new LoaderOptions())).load(
                        "hud: derecha\nhud_puerto: 9123\nhud_url: https://cdn.ejemplo.com/adaptivebingo-hud.zip"),
                CATALOGO).hud();
        assertEquals(com.shyNkindguy.bingo.core.hud.HudMode.RIGHT, personalizado.defaultMode());
        assertEquals(9123, personalizado.port());
        assertEquals("https://cdn.ejemplo.com/adaptivebingo-hud.zip", personalizado.publicUrl());

        assertEquals(com.shyNkindguy.bingo.core.hud.HudMode.MAP,
                com.shyNkindguy.bingo.core.hud.HudMode.parse("mapa").orElseThrow());
        assertEquals(com.shyNkindguy.bingo.core.hud.HudMode.OFF,
                com.shyNkindguy.bingo.core.hud.HudMode.parse("ocultar").orElseThrow());

        assertTrue(error("hud: centro").contains("no es una vista de HUD"));
        assertTrue(error("hud_puerto: 70000").contains("como mucho 65535"));
        assertTrue(error("hud_puerto: -1").contains("no puede ser negativo"));
        assertTrue(error("hud_url: ftp://ejemplo.com/pack.zip").contains("http:// o https://"));
    }
}
