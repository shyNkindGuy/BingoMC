package com.shyNkindguy.bingo.icon;

import com.shyNkindguy.bingo.ui.BingoPalette;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapPalette;
import org.bukkit.map.MinecraftFont;

import java.awt.Color;

public class IconRenderer {
    // Margen libre (en píxeles) entre el ícono y el borde de la casilla.
    private static final int CELL_MARGIN = 2;
    private static final byte[] COMPLETED_TINT = buildCompletedTintTable();

    // Dónde van los píxeles: el lienzo del mapa en el juego, una lista en los tests.
    @FunctionalInterface
    public interface PixelSink {
        void setPixel(int x, int y, byte color);
    }

    public static void drawInCell(MapCanvas canvas, int cellX, int cellY,
                                  int cellSize, IconDefinition icon, boolean completed) {
        drawInCell(canvas::setPixel, cellX, cellY, cellSize, icon, completed);
    }

    // Ícono escalado al tamaño entero más grande que entra en la casilla, y centrado.
    public static void drawInCell(PixelSink sink, int cellX, int cellY,
                                  int cellSize, IconDefinition icon, boolean completed) {
        int scale = fitScale(cellSize - 2 * CELL_MARGIN, icon.getWidth(), icon.getHeight());

        // Centrar
        int offsetX = (cellSize - icon.getWidth() * scale) / 2;
        int offsetY = (cellSize - icon.getHeight() * scale) / 2;

        drawScaled(sink, cellX + offsetX, cellY + offsetY, icon, scale, completed);
    }

    // Mayor escala entera con la que el ícono entra en `space` píxeles (nunca menos de 1).
    public static int fitScale(int space, int iconWidth, int iconHeight) {
        return Math.max(1, Math.min(space / iconWidth, space / iconHeight));
    }

    // Escalado nearest-neighbor: cada píxel del ícono se pinta como un cuadrado de scale×scale.
    public static void drawScaled(PixelSink sink, int x, int y,
                                  IconDefinition icon, int scale, boolean completed) {
        for (int iy = 0; iy < icon.getHeight(); iy++) {
            for (int ix = 0; ix < icon.getWidth(); ix++) {
                byte color = icon.getPixel(ix, iy);
                if (color == BingoPalette.TRANSPARENT) continue;

                byte painted = completed ? tintCompleted(color) : color;
                for (int sy = 0; sy < scale; sy++) {
                    for (int sx = 0; sx < scale; sx++) {
                        sink.setPixel(x + ix * scale + sx, y + iy * scale + sy, painted);
                    }
                }
            }
        }
    }

    // Atenúa y verdifica suavemente los colores del ícono en una casilla completada para que resalte el tilde.
    public static byte tintCompleted(byte color) {
        return COMPLETED_TINT[Byte.toUnsignedInt(color)];
    }

    private static byte[] buildCompletedTintTable() {
        byte[] table = new byte[256];
        Color bg = MapPalette.getColor(MapPalette.LIGHT_GREEN);
        for (int idx = 4; idx < 256; idx++) {
            try {
                Color src = MapPalette.getColor((byte) idx);
                int r = (int) Math.round(src.getRed() * 0.50 + bg.getRed() * 0.40);
                int g = (int) Math.round(src.getGreen() * 0.50 + bg.getGreen() * 0.45);
                int b = (int) Math.round(src.getBlue() * 0.50 + bg.getBlue() * 0.40);
                byte matched = MapPalette.matchColor(clampByte(r), clampByte(g), clampByte(b));
                table[idx] = matched == BingoPalette.TRANSPARENT ? (byte) idx : matched;
            } catch (RuntimeException ignored) {
                table[idx] = (byte) idx;
            }
        }
        return table;
    }

    private static int clampByte(int value) {
        return Math.max(0, Math.min(255, value));
    }

    // Dibujar contador de cantidad (ej. "6x")
    public static void drawQuantity(MapCanvas canvas, int x, int y, int quantity) {
        String text = quantity + "x";
        canvas.drawText(x, y, MinecraftFont.Font, text);
    }

    // Dibujar icono compuesto (2 materiales): cada uno centrado en su mitad de la casilla
    public static void drawComposite(MapCanvas canvas, int cellX, int cellY,
                                     int cellSize, IconDefinition icon1, IconDefinition icon2) {
        int halfSize = cellSize / 2;
        int scale = fitScale(halfSize - CELL_MARGIN,
                Math.max(icon1.getWidth(), icon2.getWidth()),
                Math.max(icon1.getHeight(), icon2.getHeight()));

        drawScaled(canvas::setPixel,
                cellX + (halfSize - icon1.getWidth() * scale) / 2,
                cellY + (cellSize - icon1.getHeight() * scale) / 2, icon1, scale, false);
        drawScaled(canvas::setPixel,
                cellX + halfSize + (halfSize - icon2.getWidth() * scale) / 2,
                cellY + (cellSize - icon2.getHeight() * scale) / 2, icon2, scale, false);
    }
}
