package com.shyNkindguy.bingo.core.game;

import com.shyNkindguy.bingo.core.catalog.Catalog;
import com.shyNkindguy.bingo.core.catalog.CatalogLoader;
import com.shyNkindguy.bingo.core.win.WinMode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

class StartRequestTest {

    private static final Catalog CATALOGO = CatalogLoader.defaults();
    private static final GameConfig CONFIG = CatalogLoader.defaultConfig(CATALOGO);

    @Test
    void sinArgumentosUsaLaBaseYLaCartillaPorDefecto() {
        StartRequest.Outcome.Ready ready = assertInstanceOf(StartRequest.Outcome.Ready.class,
                StartRequest.resolve(CATALOGO, CONFIG, new String[]{"start"}));
        assertNull(ready.profile());
        assertEquals("normal", ready.cardName());
        assertNull(ready.seed());
        assertEquals(20, ready.settings().durationMinutes());
    }

    @Test
    void aceptaPerfilCartillaYSemillaEnCualquierOrden() {
        StartRequest.Outcome.Ready soloDemo = assertInstanceOf(StartRequest.Outcome.Ready.class,
                StartRequest.resolve(CATALOGO, CONFIG, new String[]{"start", "demo"}));
        assertEquals("demo", soloDemo.profile());
        assertEquals("rapida", soloDemo.cardName());
        assertEquals(10, soloDemo.settings().durationMinutes());

        StartRequest.Outcome.Ready demoConNormal = assertInstanceOf(StartRequest.Outcome.Ready.class,
                StartRequest.resolve(CATALOGO, CONFIG, new String[]{"start", "normal", "42", "lockout"}));
        assertEquals("lockout", demoConNormal.profile());
        assertEquals("normal", demoConNormal.cardName());
        assertEquals(42L, demoConNormal.seed());
        assertEquals(new WinMode.Lockout(), demoConNormal.settings().mode());
    }

    @Test
    void rechazaDesconocidosYRepetidos() {
        StartRequest.Outcome.UnknownOption desconocido = assertInstanceOf(StartRequest.Outcome.UnknownOption.class,
                StartRequest.resolve(CATALOGO, CONFIG, new String[]{"start", "inexistente"}));
        assertEquals("inexistente", desconocido.token());

        StartRequest.Outcome.DuplicateOption dosPerfiles = assertInstanceOf(StartRequest.Outcome.DuplicateOption.class,
                StartRequest.resolve(CATALOGO, CONFIG, new String[]{"start", "demo", "caos"}));
        assertEquals("perfil", dosPerfiles.kind());

        StartRequest.Outcome.DuplicateOption dosCartillas = assertInstanceOf(StartRequest.Outcome.DuplicateOption.class,
                StartRequest.resolve(CATALOGO, CONFIG, new String[]{"start", "normal", "rapida"}));
        assertEquals("cartilla", dosCartillas.kind());

        StartRequest.Outcome.DuplicateOption dosSemillas = assertInstanceOf(StartRequest.Outcome.DuplicateOption.class,
                StartRequest.resolve(CATALOGO, CONFIG, new String[]{"start", "10", "20"}));
        assertEquals("semilla", dosSemillas.kind());
    }

    @Test
    void autocompletaPerfilesYCartillasSegunLoEscrito() {
        assertEquals(List.of("demo", "clasico", "lockout", "caos", "normal", "media", "rapida"),
                StartRequest.suggestions(CATALOGO, CONFIG, new String[]{"start", ""}));
        assertEquals(List.of("normal", "media", "rapida"),
                StartRequest.suggestions(CATALOGO, CONFIG, new String[]{"start", "demo", ""}));
        assertEquals(List.of("demo", "clasico", "lockout", "caos"),
                StartRequest.suggestions(CATALOGO, CONFIG, new String[]{"start", "rapida", ""}));
        assertEquals(List.of(),
                StartRequest.suggestions(CATALOGO, CONFIG, new String[]{"start", "1234", ""}));
    }
}
