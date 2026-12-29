package com.shyNkindguy.bingo.events;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionListenerTest {

    @Test
    void clicDerechoConElMapaEnLaManoPrincipalAbreLaCartilla() {
        assertTrue(SessionListener.opensCardOnInteract(true, true, false, false, false, true));
        assertTrue(SessionListener.opensCardOnInteract(true, false, true, false, false, true));
        // pegar o picar con clic izquierdo no abre el menú
        assertFalse(SessionListener.opensCardOnInteract(true, false, false, false, false, true));
        // otro ítem cualquiera no abre nada
        assertFalse(SessionListener.opensCardOnInteract(true, true, false, false, false, false));
    }

    @Test
    void enLaManoIzquierdaSoloAbreAgachadoAlAireConManoVacia() {
        assertTrue(SessionListener.opensCardOnInteract(false, true, false, true, true, true));
        // con comida, bloques o armas en la mano principal nunca estorba
        assertFalse(SessionListener.opensCardOnInteract(false, true, false, true, false, true));
        // sin agacharse o mirando un bloque (cofre, mesa, cama) tampoco
        assertFalse(SessionListener.opensCardOnInteract(false, true, false, false, true, true));
        assertFalse(SessionListener.opensCardOnInteract(false, false, true, true, true, true));
    }
}
