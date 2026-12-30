package com.shyNkindguy.bingo.ui.hud;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

// Mini servidor HTTP liviano del propio JDK que sirve `GET /adaptivebingo-hud.zip` en memoria para que los clientes
// descarguen automáticamente el Resource Pack del HUD al entrar, sin plugins externos ni alojamiento aparte.
public final class HudPackServer {

    public static final String PACK_PATH = "/adaptivebingo-hud.zip";

    private final Logger log;
    private HttpServer server;
    private int activePort;
    private volatile byte[] zipBytes = new byte[0];

    public HudPackServer(Logger log) {
        this.log = log;
    }

    public synchronized void updatePack(byte[] bytes) {
        this.zipBytes = bytes != null ? bytes : new byte[0];
    }

    public synchronized boolean ensurePort(int port) {
        if (port <= 0) {
            stop();
            return false;
        }
        if (server != null && activePort == port) return true;
        stop();
        try {
            HttpServer created = HttpServer.create(new InetSocketAddress(port), 0);
            created.createContext(PACK_PATH, this::handle);
            created.setExecutor(Executors.newSingleThreadExecutor(runnable -> {
                Thread t = new Thread(runnable, "AdaptiveBingo-HudPack");
                t.setDaemon(true);
                return t;
            }));
            created.start();
            server = created;
            activePort = port;
            log.info("Servidor del Resource Pack HUD activo en el puerto " + port);
            return true;
        } catch (IOException e) {
            log.warning("No se pudo abrir hud_puerto " + port + " para el Resource Pack del HUD (se usará el mapa 16×16): "
                    + e.getMessage());
            return false;
        }
    }

    public synchronized int port() {
        return server == null ? 0 : activePort;
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
            activePort = 0;
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            byte[] body = zipBytes;
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod()) && !"HEAD".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            if (body.length == 0) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", "application/zip");
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            if ("HEAD".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(200, -1);
                return;
            }
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        } finally {
            exchange.close();
        }
    }
}
