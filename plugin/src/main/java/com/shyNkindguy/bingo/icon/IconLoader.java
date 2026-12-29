package com.shyNkindguy.bingo.icon;

import com.shyNkindguy.bingo.ui.BingoPalette;
import org.bukkit.Bukkit;
import org.bukkit.map.MapPalette;
import org.bukkit.plugin.Plugin;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

// Obtiene y cachea los sprites 16×16 reales de Minecraft 1.21.11 convirtiendo las texturas oficiales del
// cliente (descargadas una sola vez de Mojang) a bytes de MapPalette en `plugins/AdaptiveBingo/cache/`.
// Así el repositorio no redistribuye PNGs con copyright de Mojang y el servidor carga ~1.480 íconos en ~3 ms.
public final class IconLoader {

    public static final int ICON_SIZE = 16;
    private static final String MC_VERSION = "1.21.11";
    private static final String MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String CACHE_FILE = "cache/icons-" + MC_VERSION + ".bin";
    private static final int CACHE_MAGIC = 0x41424931; // "ABI1"
    private static final int ALPHA_THRESHOLD = 96;

    private static final Pattern VERSION_URL = Pattern.compile(
            "\"id\"\\s*:\\s*\"" + Pattern.quote(MC_VERSION) + "\".*?\"url\"\\s*:\\s*\"([^\"]+)\"", Pattern.DOTALL);
    private static final Pattern CLIENT_URL = Pattern.compile(
            "\"client\"\\s*:\\s*\\{[^}]*?\"url\"\\s*:\\s*\"([^\"]+)\"", Pattern.DOTALL);
    private static final Pattern MODEL_REF = Pattern.compile("\"model\"\\s*:\\s*\"minecraft:([^\"]+)\"");
    private static final Pattern PARENT_REF = Pattern.compile("\"parent\"\\s*:\\s*\"minecraft:([^\"]+)\"");
    private static final Pattern TEXTURE_KV = Pattern.compile("\"([a-z0-9_]+)\"\\s*:\\s*\"minecraft:((?:item|block)/[^\"]+)\"");
    private static final Pattern HEAD_KIND = Pattern.compile("\"type\"\\s*:\\s*\"minecraft:head\"\\s*,\\s*\"kind\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern BED_COLOR = Pattern.compile("\"type\"\\s*:\\s*\"minecraft:bed\".*?\"texture\"\\s*:\\s*\"minecraft:([^\"]+)\"", Pattern.DOTALL);
    private static final List<String> TEXTURE_PRIORITY = List.of(
            "layer0", "front", "side", "all", "cross", "plant", "wool", "pattern", "top", "texture", "particle");

    private IconLoader() {
    }

    // Carga el caché si ya está en disco; si no, lo arma en segundo plano y avisa en el hilo principal (`onLoaded`).
    public static void loadAsync(Plugin plugin, Runnable onLoaded) {
        Path cache = plugin.getDataFolder().toPath().resolve(CACHE_FILE);
        Logger log = plugin.getLogger();
        if (Files.isRegularFile(cache)) {
            try {
                Map<String, byte[][]> icons = readCache(cache);
                int registered = IconRegistry.registerLoaded(icons);
                log.info("Íconos 16×16 del mapa cargados desde caché: " + registered);
                return;
            } catch (IOException e) {
                log.warning("Caché de íconos dañado, se volverá a generar: " + e.getMessage());
            }
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                Map<String, byte[][]> icons = downloadAndExtract();
                writeCache(cache, icons);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    int registered = IconRegistry.registerLoaded(icons);
                    log.info("Íconos 16×16 oficiales de Minecraft " + MC_VERSION + " listos: " + registered);
                    if (onLoaded != null) onLoaded.run();
                });
            } catch (Exception e) {
                log.warning("No se pudieron descargar las texturas 16×16 de Mojang (se usan los íconos integrados): "
                        + e.getMessage());
            }
        });
    }

    private static Map<String, byte[][]> downloadAndExtract() throws IOException, InterruptedException {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        String manifest = fetchString(http, MANIFEST_URL);
        Matcher versionMatcher = VERSION_URL.matcher(manifest);
        if (!versionMatcher.find()) throw new IOException("No se encontró la versión " + MC_VERSION + " en Mojang");

        String versionJson = fetchString(http, versionMatcher.group(1));
        Matcher clientMatcher = CLIENT_URL.matcher(versionJson);
        if (!clientMatcher.find()) throw new IOException("No se encontró client.jar en el manifiesto de " + MC_VERSION);

        HttpRequest request = HttpRequest.newBuilder(URI.create(clientMatcher.group(1)))
                .timeout(Duration.ofSeconds(45)).GET().build();
        HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode() + " bajando client.jar");
        try (InputStream body = new BufferedInputStream(response.body())) {
            return extractFromClientJar(body);
        }
    }

    private static String fetchString(HttpClient http, String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode() + " en " + url);
        return response.body();
    }

    // Lee un client.jar (o zip de prueba) en una pasada y devuelve `nombre_item` → matriz 16×16 en MapPalette.
    public static Map<String, byte[][]> extractFromClientJar(InputStream zipStream) throws IOException {
        Map<String, String> itemDefs = new LinkedHashMap<>();
        Map<String, String> models = new HashMap<>();
        Map<String, byte[]> textures = new HashMap<>();

        try (ZipInputStream zip = new ZipInputStream(zipStream)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                String name = entry.getName();
                if (name.startsWith("assets/minecraft/items/") && name.endsWith(".json")) {
                    String item = name.substring("assets/minecraft/items/".length(), name.length() - 5);
                    itemDefs.put(item, new String(zip.readAllBytes(), StandardCharsets.UTF_8));
                } else if (name.startsWith("assets/minecraft/models/") && name.endsWith(".json")) {
                    String model = name.substring("assets/minecraft/models/".length(), name.length() - 5);
                    models.put(model, new String(zip.readAllBytes(), StandardCharsets.UTF_8));
                } else if (name.startsWith("assets/minecraft/textures/") && name.endsWith(".png")) {
                    String rel = name.substring("assets/minecraft/textures/".length(), name.length() - 4);
                    if (rel.startsWith("item/") || rel.startsWith("block/") || isRelevantEntityTexture(rel)) {
                        textures.put(rel, zip.readAllBytes());
                    }
                }
            }
        }

        Map<String, byte[][]> convertedCache = new HashMap<>();
        Map<String, byte[][]> result = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : itemDefs.entrySet()) {
            String item = entry.getKey();
            byte[][] pixels = resolvePixels(item, entry.getValue(), models, textures, convertedCache);
            if (pixels != null) result.put(item, pixels);
        }
        return result;
    }

    private static boolean isRelevantEntityTexture(String rel) {
        return rel.startsWith("entity/zombie/") || rel.startsWith("entity/creeper/")
                || rel.startsWith("entity/skeleton/") || rel.startsWith("entity/wither/")
                || rel.startsWith("entity/piglin/") || rel.startsWith("entity/enderdragon/")
                || rel.startsWith("entity/player/") || rel.startsWith("entity/chest/")
                || rel.startsWith("entity/bed/") || rel.equals("entity/shield_base_nopattern");
    }

    private static byte[][] resolvePixels(String item, String itemJson, Map<String, String> models,
                                          Map<String, byte[]> textures, Map<String, byte[][]> converted) {
        if (textures.containsKey("item/" + item)) {
            return converted.computeIfAbsent("item/" + item, key -> toMapPixels(textures.get(key)));
        }

        Matcher head = HEAD_KIND.matcher(itemJson);
        if (head.find() || item.equals("player_head")) {
            String kind = item.equals("player_head") ? "player" : head.group(1);
            return extractHead(kind, textures);
        }
        if (itemJson.contains("\"minecraft:shield\"")) {
            return extractEntityCrop(textures.get("entity/shield_base_nopattern"), 2, 2, 10, 18);
        }
        if (itemJson.contains("\"minecraft:chest\"")) {
            String tex = item.equals("ender_chest") ? "entity/chest/ender"
                    : item.contains("copper") ? "entity/chest/copper" : "entity/chest/normal";
            return extractChest(textures.get(tex));
        }
        Matcher bed = BED_COLOR.matcher(itemJson);
        if (bed.find()) {
            return extractEntityCrop(textures.get("entity/bed/" + bed.group(1)), 6, 6, 16, 16);
        }

        String chosenModel = pickModel(itemJson);
        Set<String> visited = new HashSet<>();
        while (chosenModel != null && visited.add(chosenModel)) {
            String modelJson = models.get(chosenModel);
            if (modelJson == null) break;
            Map<String, String> texMap = new LinkedHashMap<>();
            Matcher kv = TEXTURE_KV.matcher(modelJson);
            while (kv.find()) texMap.put(kv.group(1), kv.group(2));

            for (String preferred : TEXTURE_PRIORITY) {
                String candidate = texMap.get(preferred);
                if (candidate != null && textures.containsKey(candidate)) {
                    return converted.computeIfAbsent(candidate, key -> toMapPixels(textures.get(key)));
                }
            }
            for (String candidate : texMap.values()) {
                if (textures.containsKey(candidate)) {
                    return converted.computeIfAbsent(candidate, key -> toMapPixels(textures.get(key)));
                }
            }
            Matcher parent = PARENT_REF.matcher(modelJson);
            chosenModel = parent.find() ? parent.group(1) : null;
        }

        if (textures.containsKey("block/" + item)) {
            return converted.computeIfAbsent("block/" + item, key -> toMapPixels(textures.get(key)));
        }
        for (String suffix : List.of("_side", "_front", "_top", "_00", "_stage3")) {
            String key = "block/" + item + suffix;
            if (textures.containsKey(key)) {
                return converted.computeIfAbsent(key, k -> toMapPixels(textures.get(k)));
            }
        }
        return null;
    }

    private static String pickModel(String itemJson) {
        List<String> found = MODEL_REF.matcher(itemJson).results().map(m -> m.group(1)).toList();
        if (found.contains("item/compass_16")) return "item/compass_16";
        if (found.contains("item/clock_00")) return "item/clock_00";
        return found.isEmpty() ? null : found.get(0);
    }

    // Convierte un PNG (16×16 o tira animada 16×N) en una matriz 16×16 de colores de MapPalette.
    public static byte[][] toMapPixels(BufferedImage image) {
        int side = Math.min(image.getWidth(), image.getHeight());
        byte[][] out = new byte[ICON_SIZE][ICON_SIZE];
        for (int y = 0; y < ICON_SIZE; y++) {
            int sy = y * side / ICON_SIZE;
            for (int x = 0; x < ICON_SIZE; x++) {
                int sx = x * side / ICON_SIZE;
                out[y][x] = argbToMapColor(image.getRGB(sx, sy));
            }
        }
        return out;
    }

    private static byte[][] toMapPixels(byte[] png) {
        if (png == null) return null;
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            return image == null ? null : toMapPixels(image);
        } catch (IOException e) {
            return null;
        }
    }

    private static byte[][] extractHead(String kind, Map<String, byte[]> textures) {
        String entityPath = switch (kind) {
            case "zombie" -> "entity/zombie/zombie";
            case "creeper" -> "entity/creeper/creeper";
            case "skeleton" -> "entity/skeleton/skeleton";
            case "wither_skeleton" -> "entity/skeleton/wither_skeleton";
            case "piglin" -> "entity/piglin/piglin";
            case "dragon" -> "entity/enderdragon/dragon";
            default -> "entity/player/wide/steve";
        };
        byte[] png = textures.get(entityPath);
        if (png == null && kind.equals("wither_skeleton")) png = textures.get("entity/wither/wither");
        if (png == null) return null;
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
            if (img == null || img.getWidth() < 16 || img.getHeight() < 16) return null;
            int fx = kind.equals("dragon") ? 176 : 8;
            int fy = kind.equals("dragon") ? 44 : 8;
            int fw = kind.equals("dragon") ? 16 : 8;
            if (fx + fw > img.getWidth() || fy + fw > img.getHeight()) return toMapPixels(img);
            byte[][] out = new byte[ICON_SIZE][ICON_SIZE];
            for (int y = 0; y < ICON_SIZE; y++) {
                for (int x = 0; x < ICON_SIZE; x++) {
                    int argb = img.getRGB(fx + (x * fw / ICON_SIZE), fy + (y * fw / ICON_SIZE));
                    if (fw == 8 && img.getWidth() >= 48) {
                        int hat = img.getRGB(40 + (x / 2), 8 + (y / 2));
                        if (((hat >>> 24) & 0xFF) >= ALPHA_THRESHOLD) argb = hat;
                    }
                    out[y][x] = argbToMapColor(argb);
                }
            }
            return out;
        } catch (IOException e) {
            return null;
        }
    }

    private static byte[][] extractChest(byte[] png) {
        return extractEntityCrop(png, 14, 14, 14, 14);
    }

    private static byte[][] extractEntityCrop(byte[] png, int cx, int cy, int cw, int ch) {
        if (png == null) return null;
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
            if (img == null) return null;
            int w = Math.min(cw, img.getWidth() - Math.min(cx, img.getWidth() - 1));
            int h = Math.min(ch, img.getHeight() - Math.min(cy, img.getHeight() - 1));
            if (w <= 0 || h <= 0) return toMapPixels(img);
            byte[][] out = new byte[ICON_SIZE][ICON_SIZE];
            for (int y = 0; y < ICON_SIZE; y++) {
                for (int x = 0; x < ICON_SIZE; x++) {
                    int sx = Math.min(img.getWidth() - 1, cx + (x * w / ICON_SIZE));
                    int sy = Math.min(img.getHeight() - 1, cy + (y * h / ICON_SIZE));
                    out[y][x] = argbToMapColor(img.getRGB(sx, sy));
                }
            }
            return out;
        } catch (IOException e) {
            return null;
        }
    }

    private static byte argbToMapColor(int argb) {
        int alpha = (argb >>> 24) & 0xFF;
        if (alpha < ALPHA_THRESHOLD) return BingoPalette.TRANSPARENT;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        byte matched = MapPalette.matchColor(r, g, b);
        return matched == BingoPalette.TRANSPARENT ? MapPalette.DARK_GRAY : matched;
    }

    public static void writeCache(Path target, Map<String, byte[][]> icons) throws IOException {
        Files.createDirectories(target.getParent());
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
            out.writeInt(CACHE_MAGIC);
            out.writeInt(icons.size());
            for (Map.Entry<String, byte[][]> entry : icons.entrySet()) {
                out.writeUTF(entry.getKey());
                byte[][] pixels = entry.getValue();
                for (int y = 0; y < ICON_SIZE; y++) {
                    out.write(pixels[y], 0, ICON_SIZE);
                }
            }
        }
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public static Map<String, byte[][]> readCache(Path source) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(source)))) {
            if (in.readInt() != CACHE_MAGIC) throw new IOException("Encabezado de caché inválido");
            int count = in.readInt();
            if (count < 0 || count > 10_000) throw new IOException("Cantidad de íconos fuera de rango: " + count);
            Map<String, byte[][]> icons = new LinkedHashMap<>(count);
            for (int i = 0; i < count; i++) {
                String key = in.readUTF();
                byte[][] pixels = new byte[ICON_SIZE][ICON_SIZE];
                for (int y = 0; y < ICON_SIZE; y++) {
                    in.readFully(pixels[y]);
                }
                icons.put(key, pixels);
            }
            return icons;
        }
    }
}
