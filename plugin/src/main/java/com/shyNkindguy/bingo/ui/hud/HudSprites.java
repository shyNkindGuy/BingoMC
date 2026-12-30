package com.shyNkindguy.bingo.ui.hud;

import com.shyNkindguy.bingo.icon.IconDefinition;
import com.shyNkindguy.bingo.ui.BingoPalette;
import org.bukkit.map.MapPalette;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

// Genera en memoria todos los PNGs propios (100 % originales, sin assets de Mojang) del Resource Pack del HUD:
// casillas de 18×18, marcos dentados para logros, emblemas por tipo y condición, tilde, bloqueo, micro-dígitos
// contorneados (4×18) y conversión de cualquier IconDefinition para ítems especiales o modo offline.
// Cada sprite lleva un píxel ancla casi invisible (`alpha = 4`) en la última columna para fijar su ancho exacto.
public final class HudSprites {

    public static final int SLOT_SIZE = 18;
    public static final int SLOT_ADVANCE = SLOT_SIZE + 1; // 19 px en BitmapProvider
    public static final int DIGIT_WIDTH = 4;
    public static final int DIGIT_ADVANCE = DIGIT_WIDTH + 1; // 5 px en BitmapProvider
    private static final int ANCHOR_ARGB = 0x04FFFFFF;

    private static final Map<Character, int[][]> DIGITS = Map.ofEntries(
            Map.entry('0', new int[][]{{1, 1, 1}, {1, 0, 1}, {1, 0, 1}, {1, 0, 1}, {1, 1, 1}}),
            Map.entry('1', new int[][]{{0, 1, 0}, {1, 1, 0}, {0, 1, 0}, {0, 1, 0}, {1, 1, 1}}),
            Map.entry('2', new int[][]{{1, 1, 1}, {0, 0, 1}, {1, 1, 1}, {1, 0, 0}, {1, 1, 1}}),
            Map.entry('3', new int[][]{{1, 1, 1}, {0, 0, 1}, {0, 1, 1}, {0, 0, 1}, {1, 1, 1}}),
            Map.entry('4', new int[][]{{1, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 0, 1}, {0, 0, 1}}),
            Map.entry('5', new int[][]{{1, 1, 1}, {1, 0, 0}, {1, 1, 1}, {0, 0, 1}, {1, 1, 1}}),
            Map.entry('6', new int[][]{{1, 1, 1}, {1, 0, 0}, {1, 1, 1}, {1, 0, 1}, {1, 1, 1}}),
            Map.entry('7', new int[][]{{1, 1, 1}, {0, 0, 1}, {0, 1, 0}, {0, 1, 0}, {0, 1, 0}}),
            Map.entry('8', new int[][]{{1, 1, 1}, {1, 0, 1}, {1, 1, 1}, {1, 0, 1}, {1, 1, 1}}),
            Map.entry('9', new int[][]{{1, 1, 1}, {1, 0, 1}, {1, 1, 1}, {0, 0, 1}, {1, 1, 1}}),
            Map.entry('/', new int[][]{{0, 0, 1}, {0, 0, 1}, {0, 1, 0}, {1, 0, 0}, {1, 0, 0}})
    );

    private HudSprites() {
    }

    public static byte[] transparentBossBar() {
        return toPng(new BufferedImage(5, 5, BufferedImage.TYPE_INT_ARGB));
    }

    public static byte[] slotPending() {
        return beveledSlot(rgba(28, 33, 43, 200), rgba(110, 122, 145, 235), rgba(18, 22, 30, 235));
    }

    public static byte[] slotCompleted() {
        return beveledSlot(rgba(30, 118, 56, 215), rgba(105, 230, 135, 245), rgba(18, 75, 35, 240));
    }

    public static byte[] slotLocked() {
        return beveledSlot(rgba(78, 24, 30, 210), rgba(200, 70, 75, 235), rgba(45, 12, 16, 240));
    }

    // Marco dentado estilo Advancement de Minecraft para reconocer las tareas de `logro` de un vistazo.
    public static byte[] slotAdvancement(boolean completed) {
        BufferedImage img = new BufferedImage(SLOT_SIZE, SLOT_SIZE, BufferedImage.TYPE_INT_ARGB);
        int body = completed ? rgba(36, 125, 62, 220) : rgba(48, 38, 22, 210);
        int outer = completed ? rgba(250, 215, 75, 250) : rgba(205, 155, 55, 240);
        int inner = completed ? rgba(120, 240, 145, 245) : rgba(125, 90, 35, 230);

        for (int y = 1; y < SLOT_SIZE - 1; y++) {
            for (int x = 1; x < SLOT_SIZE - 1; x++) {
                boolean cornerCut = (x == 1 || x == SLOT_SIZE - 2) && (y == 1 || y == SLOT_SIZE - 2);
                if (!cornerCut) img.setRGB(x, y, body);
            }
        }
        for (int i = 3; i < SLOT_SIZE - 3; i++) {
            img.setRGB(i, 0, outer);
            img.setRGB(i, SLOT_SIZE - 1, outer);
            img.setRGB(0, i, outer);
            img.setRGB(SLOT_SIZE - 1, i, outer);
            img.setRGB(i, 1, inner);
            img.setRGB(i, SLOT_SIZE - 2, inner);
            img.setRGB(1, i, inner);
            img.setRGB(SLOT_SIZE - 2, i, inner);
        }
        // Puntas doradas en las 4 esquinas
        for (int cx : new int[]{1, SLOT_SIZE - 3}) {
            for (int cy : new int[]{1, SLOT_SIZE - 3}) {
                img.setRGB(cx, cy, outer);
                img.setRGB(cx + 1, cy, outer);
                img.setRGB(cx, cy + 1, outer);
                img.setRGB(cx + 1, cy + 1, inner);
            }
        }
        anchor(img);
        return toPng(img);
    }

    private static byte[] beveledSlot(int fill, int lightBorder, int darkBorder) {
        BufferedImage img = new BufferedImage(SLOT_SIZE, SLOT_SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 1; y < SLOT_SIZE - 1; y++) {
            for (int x = 1; x < SLOT_SIZE - 1; x++) {
                img.setRGB(x, y, fill);
            }
        }
        for (int i = 1; i < SLOT_SIZE - 1; i++) {
            img.setRGB(i, 0, lightBorder);
            img.setRGB(0, i, lightBorder);
            img.setRGB(i, SLOT_SIZE - 1, darkBorder);
            img.setRGB(SLOT_SIZE - 1, i, darkBorder);
        }
        anchor(img);
        return toPng(img);
    }

    // Emblemas arriba a la izquierda (x=1..6, y=1..6) dentro del lienzo de 18×18.
    public static byte[] badgeKill() {
        return stamp18(1, 1, new int[][]{
                {0, 0, 0, 0, 2},
                {0, 0, 0, 2, 1},
                {3, 0, 2, 1, 0},
                {0, 3, 2, 0, 0},
                {3, 0, 3, 0, 0},
        }, rgba(235, 240, 250, 255), rgba(140, 150, 170, 255), rgba(235, 70, 65, 255));
    }

    public static byte[] badgeStat() {
        return stamp18(1, 1, new int[][]{
                {0, 0, 0, 0, 1},
                {0, 0, 2, 0, 1},
                {0, 0, 2, 0, 1},
                {3, 0, 2, 0, 1},
                {3, 0, 2, 0, 1},
        }, rgba(90, 220, 255, 255), rgba(70, 175, 245, 255), rgba(55, 130, 225, 255));
    }

    public static byte[] badgeSet() {
        return stamp18(1, 1, new int[][]{
                {0, 1, 1, 1, 0},
                {1, 2, 2, 2, 1},
                {0, 1, 1, 1, 0},
                {3, 0, 0, 0, 3},
                {0, 3, 3, 3, 0},
        }, rgba(255, 215, 80, 255), rgba(255, 245, 170, 255), rgba(215, 155, 40, 255));
    }

    // Emblemas de condición abajo a la izquierda (x=1..6, y=12..16) dentro del lienzo de 18×18.
    public static byte[] condNether() {
        return stamp18(1, 12, new int[][]{
                {0, 0, 1, 0, 0},
                {0, 1, 2, 1, 0},
                {1, 2, 2, 1, 0},
                {1, 2, 3, 2, 1},
                {0, 1, 1, 1, 0},
        }, rgba(245, 85, 35, 255), rgba(255, 195, 55, 255), rgba(255, 245, 160, 255));
    }

    public static byte[] condEnd() {
        return stamp18(1, 12, new int[][]{
                {0, 1, 1, 1, 0},
                {1, 2, 3, 2, 1},
                {1, 2, 3, 2, 1},
                {1, 2, 3, 2, 1},
                {0, 1, 1, 1, 0},
        }, rgba(155, 70, 225, 255), rgba(190, 245, 180, 255), rgba(35, 15, 55, 255));
    }

    public static byte[] condNight() {
        return stamp18(1, 12, new int[][]{
                {0, 1, 1, 0, 0},
                {1, 2, 0, 0, 0},
                {1, 2, 0, 0, 0},
                {1, 2, 0, 0, 0},
                {0, 1, 1, 0, 0},
        }, rgba(130, 175, 255, 255), rgba(235, 245, 255, 255), 0);
    }

    public static byte[] condDay() {
        return stamp18(1, 12, new int[][]{
                {1, 0, 1, 0, 1},
                {0, 2, 2, 2, 0},
                {1, 2, 2, 2, 1},
                {0, 2, 2, 2, 0},
                {1, 0, 1, 0, 1},
        }, rgba(255, 185, 45, 255), rgba(255, 240, 110, 255), 0);
    }

    public static byte[] condDepth() {
        return stamp18(1, 12, new int[][]{
                {0, 0, 1, 0, 0},
                {0, 0, 1, 0, 0},
                {1, 0, 2, 0, 1},
                {0, 1, 2, 1, 0},
                {0, 0, 2, 0, 0},
        }, rgba(150, 210, 255, 255), rgba(80, 165, 245, 255), 0);
    }

    public static byte[] condNoDeath() {
        return stamp18(1, 12, new int[][]{
                {0, 1, 0, 1, 0},
                {1, 2, 1, 1, 1},
                {1, 1, 1, 1, 1},
                {0, 1, 1, 1, 0},
                {0, 0, 1, 0, 0},
        }, rgba(250, 195, 50, 255), rgba(255, 245, 175, 255), 0);
    }

    public static byte[] condBiome() {
        return stamp18(1, 12, new int[][]{
                {0, 0, 1, 0, 0},
                {0, 2, 1, 2, 0},
                {1, 1, 3, 1, 1},
                {0, 2, 1, 2, 0},
                {0, 0, 1, 0, 0},
        }, rgba(195, 105, 255, 255), rgba(110, 235, 195, 255), rgba(255, 255, 255, 255));
    }

    public static byte[] overlayCheck() {
        return stamp18(9, 10, new int[][]{
                {0, 0, 0, 0, 0, 0, 1, 1},
                {0, 0, 0, 0, 0, 1, 2, 1},
                {0, 0, 0, 0, 1, 2, 1, 0},
                {1, 1, 0, 1, 2, 1, 0, 0},
                {1, 2, 1, 2, 1, 0, 0, 0},
                {0, 1, 2, 1, 0, 0, 0, 0},
                {0, 0, 1, 0, 0, 0, 0, 0},
        }, rgba(12, 65, 28, 255), rgba(130, 255, 155, 255), 0);
    }

    public static byte[] overlayLocked() {
        BufferedImage img = new BufferedImage(SLOT_SIZE, SLOT_SIZE, BufferedImage.TYPE_INT_ARGB);
        int dark = rgba(70, 10, 15, 240);
        int red = rgba(245, 65, 65, 250);
        for (int i = 3; i < SLOT_SIZE - 3; i++) {
            img.setRGB(i, i, red);
            img.setRGB(SLOT_SIZE - 1 - i, i, red);
            if (i + 1 < SLOT_SIZE - 2) {
                img.setRGB(i + 1, i, dark);
                img.setRGB(SLOT_SIZE - 2 - i, i, dark);
            }
        }
        anchor(img);
        return toPng(img);
    }

    // Micro-dígito 4×18 con contorno negro de 1 px (en y = 11..16) para leerse nítido sobre cualquier textura.
    public static byte[] digit(char ch) {
        int[][] glyph = DIGITS.get(ch);
        if (glyph == null) throw new IllegalArgumentException("Dígito no soportado: " + ch);
        BufferedImage img = new BufferedImage(DIGIT_WIDTH, SLOT_SIZE, BufferedImage.TYPE_INT_ARGB);
        int outline = rgba(15, 18, 24, 245);
        int white = rgba(255, 255, 255, 255);
        int topY = 11;
        for (int gy = 0; gy < glyph.length; gy++) {
            for (int gx = 0; gx < glyph[gy].length; gx++) {
                if (glyph[gy][gx] == 0) continue;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int px = gx + dx;
                        int py = topY + gy + dy;
                        if (px >= 0 && px < DIGIT_WIDTH && py >= 0 && py < SLOT_SIZE) {
                            img.setRGB(px, py, outline);
                        }
                    }
                }
            }
        }
        for (int gy = 0; gy < glyph.length; gy++) {
            for (int gx = 0; gx < glyph[gy].length; gx++) {
                if (glyph[gy][gx] == 1) img.setRGB(gx, topY + gy, white);
            }
        }
        if (((img.getRGB(DIGIT_WIDTH - 1, 0) >>> 24) & 0xFF) == 0) {
            img.setRGB(DIGIT_WIDTH - 1, 0, ANCHOR_ARGB);
        }
        return toPng(img);
    }

    // Convierte un IconDefinition (16×16 o 8×8) en un sprite 18×18 centrado (14×14 interior) para ítems de entidad
    // (cabezas, escudos, cofres, camas) o cuando el servidor corre offline sin client.jar.
    public static byte[] fromIconDefinition(IconDefinition icon) {
        BufferedImage img = new BufferedImage(SLOT_SIZE, SLOT_SIZE, BufferedImage.TYPE_INT_ARGB);
        int inner = 14;
        for (int y = 0; y < inner; y++) {
            int sy = y * icon.getHeight() / inner;
            for (int x = 0; x < inner; x++) {
                int sx = x * icon.getWidth() / inner;
                byte pixel = icon.getPixel(sx, sy);
                if (pixel == BingoPalette.TRANSPARENT) continue;
                Color c = MapPalette.getColor(pixel);
                img.setRGB(2 + x, 2 + y, rgba(c.getRed(), c.getGreen(), c.getBlue(), 255));
            }
        }
        anchor(img);
        return toPng(img);
    }

    private static byte[] stamp18(int ox, int oy, int[][] pattern, int c1, int c2, int c3) {
        BufferedImage img = new BufferedImage(SLOT_SIZE, SLOT_SIZE, BufferedImage.TYPE_INT_ARGB);
        int outline = rgba(12, 14, 20, 225);
        for (int py = 0; py < pattern.length; py++) {
            for (int px = 0; px < pattern[py].length; px++) {
                if (pattern[py][px] == 0) continue;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int tx = ox + px + dx;
                        int ty = oy + py + dy;
                        if (tx >= 0 && tx < SLOT_SIZE && ty >= 0 && ty < SLOT_SIZE) {
                            img.setRGB(tx, ty, outline);
                        }
                    }
                }
            }
        }
        for (int py = 0; py < pattern.length; py++) {
            for (int px = 0; px < pattern[py].length; px++) {
                int code = pattern[py][px];
                if (code == 0) continue;
                int color = code == 1 ? c1 : code == 2 ? c2 : c3;
                img.setRGB(ox + px, oy + py, color);
            }
        }
        anchor(img);
        return toPng(img);
    }

    private static void anchor(BufferedImage img) {
        if (((img.getRGB(SLOT_SIZE - 1, 0) >>> 24) & 0xFF) == 0) {
            img.setRGB(SLOT_SIZE - 1, 0, ANCHOR_ARGB);
        }
    }

    private static int rgba(int r, int g, int b, int a) {
        return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    private static byte[] toPng(BufferedImage img) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo codificar PNG del HUD", e);
        }
    }
}
