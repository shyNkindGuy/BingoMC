package com.shyNkindguy.bingo.icon;

import com.shyNkindguy.bingo.ui.BingoPalette;
import org.bukkit.map.MapPalette;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IconLoaderTest {

    @Test
    void conviertePng16x16YTirasAnimadasRespetandoTransparencia() {
        // Tira animada de 16×32: el primer cuadro arriba es rojo con esquina transparente y el segundo es azul.
        BufferedImage strip = new BufferedImage(16, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                strip.setRGB(x, y, (x == 0 && y == 0) ? 0x00000000 : new Color(220, 30, 30, 255).getRGB());
                strip.setRGB(x, y + 16, new Color(30, 30, 220, 255).getRGB());
            }
        }
        byte[][] pixels = IconLoader.toMapPixels(strip);
        assertEquals(16, pixels.length);
        assertEquals(16, pixels[0].length);
        assertEquals(BingoPalette.TRANSPARENT, pixels[0][0]);
        assertEquals(MapPalette.matchColor(220, 30, 30), pixels[8][8]);
        assertNotEquals(MapPalette.matchColor(30, 30, 220), pixels[8][8]);
    }

    @Test
    void extraeItemsBloquesYCabezasDeUnClientJarYLosGuardaEnCache(@TempDir Path tempDir) throws IOException {
        ByteArrayOutputStream zipBytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(zipBytes)) {
            putText(zip, "assets/minecraft/items/emerald.json",
                    "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"minecraft:item/emerald\"}}");
            putPng(zip, "assets/minecraft/textures/item/emerald.png", 16, 16, new Color(40, 200, 80));

            putText(zip, "assets/minecraft/items/barrel.json",
                    "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"minecraft:block/barrel\"}}");
            putText(zip, "assets/minecraft/models/block/barrel.json",
                    "{\"textures\":{\"side\":\"minecraft:block/barrel_side\"}}");
            putPng(zip, "assets/minecraft/textures/block/barrel_side.png", 16, 16, new Color(140, 95, 50));

            putText(zip, "assets/minecraft/items/zombie_head.json",
                    "{\"model\":{\"type\":\"minecraft:special\",\"model\":{\"type\":\"minecraft:head\",\"kind\":\"zombie\"}}}");
            putPng(zip, "assets/minecraft/textures/entity/zombie/zombie.png", 64, 64, new Color(80, 150, 70));

            putText(zip, "assets/minecraft/items/prismarine_shard.json",
                    "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"minecraft:item/prismarine_shard\"}}");
            putPng(zip, "assets/minecraft/textures/item/prismarine_shard.png", 16, 64, new Color(60, 180, 170));
        }

        IconLoader.ExtractedAssets assets = IconLoader.extractAssetsFromClientJar(new ByteArrayInputStream(zipBytes.toByteArray()));
        Map<String, byte[][]> extracted = assets.mapIcons();
        assertTrue(extracted.containsKey("emerald"));
        assertTrue(extracted.containsKey("barrel"));
        assertTrue(extracted.containsKey("zombie_head"));
        assertTrue(extracted.containsKey("prismarine_shard"));
        assertNotEquals(extracted.get("emerald")[5][5], extracted.get("barrel")[5][5]);

        Map<String, ClientTextureRef> hudRefs = assets.hudTextures();
        assertEquals(new ClientTextureRef("minecraft:item/emerald.png", 1, 16, 16), hudRefs.get("emerald"));
        assertEquals(15, hudRefs.get("emerald").advanceAt14());
        assertEquals(22, hudRefs.get("emerald").advanceAt(21));
        assertEquals(new ClientTextureRef("minecraft:block/barrel_side.png", 1, 16, 16), hudRefs.get("barrel"));
        assertEquals(new ClientTextureRef("minecraft:item/prismarine_shard.png", 4, 16, 16), hudRefs.get("prismarine_shard"));
        // Las cabezas 3D de entidad no son texturas item/* ni block/*: el HUD les genera su sprite dedicado.
        assertTrue(!hudRefs.containsKey("zombie_head"));

        Path cache = tempDir.resolve("cache/icons-test.bin");
        IconLoader.writeCache(cache, extracted);
        Map<String, byte[][]> reloaded = IconLoader.readCache(cache);
        assertEquals(extracted.keySet(), reloaded.keySet());
        for (String key : extracted.keySet()) {
            for (int y = 0; y < 16; y++) {
                assertArrayEquals(extracted.get(key)[y], reloaded.get(key)[y]);
            }
        }

        Path hudCache = tempDir.resolve("cache/hud-textures-test.bin");
        IconLoader.writeHudCache(hudCache, hudRefs);
        assertEquals(hudRefs, IconLoader.readHudCache(hudCache));
    }

    private static void putText(ZipOutputStream zip, String path, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static void putPng(ZipOutputStream zip, String path, int w, int h, Color color) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) img.setRGB(x, y, color.getRGB());
        }
        zip.putNextEntry(new ZipEntry(path));
        ImageIO.write(img, "png", zip);
        zip.closeEntry();
    }
}
