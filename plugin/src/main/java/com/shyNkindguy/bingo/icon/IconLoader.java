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
// cliente (descargadas una sola vez de Mojang) a bytes de MapPalette en `plugins/AdaptiveBingo/cache/`, junto con
// las referencias `ClientTextureRef` (ruta en el cliente + cuadros + avance en px) para la fuente del HUD superior.
public final class IconLoader {

    public static final int ICON_SIZE = 16;
    public static final int HUD_ITEM_HEIGHT = 14;
    private static final String MC_VERSION = "1.21.11";
    private static final String MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static final String CACHE_FILE = "cache/icons-" + MC_VERSION + ".bin";
    private static final String HUD_CACHE_FILE = "cache/hud-textures-" + MC_VERSION + ".bin";
    private static final int CACHE_MAGIC = 0x41424931; // "ABI1"
    private static final int HUD_CACHE_MAGIC = 0x41424831; // "ABH1"
    private static final int ALPHA_THRESHOLD = 96;

    public record ExtractedAssets(Map<String, byte[][]> mapIcons, Map<String, ClientTextureRef> hudTextures) {
    }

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
        Path hudCache = plugin.getDataFolder().toPath().resolve(HUD_CACHE_FILE);
        Logger log = plugin.getLogger();
        if (Files.isRegularFile(cache) && Files.isRegularFile(hudCache)) {
            try {
                Map<String, byte[][]> icons = readCache(cache);
                Map<String, ClientTextureRef> hudRefs = readHudCache(hudCache);
                int registered = IconRegistry.registerLoaded(icons);
                IconRegistry.registerClientTextures(hudRefs);
                log.info("Íconos 16×16 del mapa y metadatos del HUD cargados desde caché: " + registered);
                if (onLoaded != null) onLoaded.run();
                return;
            } catch (IOException e) {
                log.warning("Caché de íconos dañado, se volverá a generar: " + e.getMessage());
            }
        }

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                ExtractedAssets assets = downloadAndExtract();
                writeCache(cache, assets.mapIcons());
                writeHudCache(hudCache, assets.hudTextures());
                Bukkit.getScheduler().runTask(plugin, () -> {
                    int registered = IconRegistry.registerLoaded(assets.mapIcons());
                    IconRegistry.registerClientTextures(assets.hudTextures());
                    log.info("Íconos 16×16 oficiales de Minecraft " + MC_VERSION + " listos: " + registered);
                    if (onLoaded != null) onLoaded.run();
                });
            } catch (Exception e) {
                log.warning("No se pudieron descargar las texturas 16×16 de Mojang (se usan los íconos integrados): "
                        + e.getMessage());
            }
        });
    }

    private static ExtractedAssets downloadAndExtract() throws IOException, InterruptedException {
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
            return extractAssetsFromClientJar(body);
        }
    }

    private static String fetchString(HttpClient http, String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode() + " en " + url);
        return response.body();
    }

    public static Map<String, byte[][]> extractFromClientJar(InputStream zipStream) throws IOException {
        return extractAssetsFromClientJar(zipStream).mapIcons();
    }

    // Lee un client.jar (o zip de prueba) en una pasada y devuelve las matrices 16×16 del mapa más las referencias
    // de textura `minecraft:item/*` o `minecraft:block/*` con su avance exacto para la fuente del HUD.
    public static ExtractedAssets extractAssetsFromClientJar(InputStream zipStream) throws IOException {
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
        Map<String, ClientTextureRef> refCache = new HashMap<>();
        Map<String, byte[][]> mapResult = new LinkedHashMap<>();
        Map<String, ClientTextureRef> hudResult = new LinkedHashMap<>();

        for (Map.Entry<String, String> entry : itemDefs.entrySet()) {
            String item = entry.getKey();
            String directPath = resolveDirectTexturePath(item, entry.getValue(), models, textures);
            if (directPath != null) {
                byte[][] pixels = convertedCache.computeIfAbsent(directPath, key -> toMapPixels(textures.get(key)));
                if (pixels != null) mapResult.put(item, pixels);
                ClientTextureRef ref = refCache.computeIfAbsent(directPath, key -> toClientTextureRef(key, textures.get(key)));
                if (ref != null) hudResult.put(item, ref);
                continue;
            }
            byte[][] specialPixels = resolveSpecialEntityPixels(item, entry.getValue(), textures);
            if (specialPixels != null) mapResult.put(item, specialPixels);
        }
        return new ExtractedAssets(mapResult, hudResult);
    }

    private static boolean isRelevantEntityTexture(String rel) {
        return rel.startsWith("entity/zombie/") || rel.startsWith("entity/creeper/")
                || rel.startsWith("entity/skeleton/") || rel.startsWith("entity/wither/")
                || rel.startsWith("entity/piglin/") || rel.startsWith("entity/enderdragon/")
                || rel.startsWith("entity/player/") || rel.startsWith("entity/chest/")
                || rel.startsWith("entity/bed/") || rel.equals("entity/shield_base_nopattern");
    }

    private static String resolveDirectTexturePath(String item, String itemJson, Map<String, String> models,
                                                   Map<String, byte[]> textures) {
        if (textures.containsKey("item/" + item)) return "item/" + item;
        if (HEAD_KIND.matcher(itemJson).find() || item.equals("player_head")
                || itemJson.contains("\"minecraft:shield\"") || itemJson.contains("\"minecraft:chest\"")
                || BED_COLOR.matcher(itemJson).find()) {
            return null;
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
                if (candidate != null && textures.containsKey(candidate)) return candidate;
            }
            for (String candidate : texMap.values()) {
                if (textures.containsKey(candidate)) return candidate;
            }
            Matcher parent = PARENT_REF.matcher(modelJson);
            chosenModel = parent.find() ? parent.group(1) : null;
        }

        if (textures.containsKey("block/" + item)) return "block/" + item;
        for (String suffix : List.of("_side", "_front", "_top", "_00", "_stage3")) {
            String key = "block/" + item + suffix;
            if (textures.containsKey(key)) return key;
        }
        return null;
    }

    private static byte[][] resolveSpecialEntityPixels(String item, String itemJson, Map<String, byte[]> textures) {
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
            return extractEntityCrop(textures.get(tex), 14, 14, 14, 14);
        }
        Matcher bed = BED_COLOR.matcher(itemJson);
        if (bed.find()) {
            return extractEntityCrop(textures.get("entity/bed/" + bed.group(1)), 6, 6, 16, 16);
        }
        return null;
    }

    // Misma cuenta que BitmapProvider del cliente 1.21.11: advance = (int)(0.5 + actualWidth * (height / frameH)) + 1.
    public static ClientTextureRef toClientTextureRef(String relativePath, BufferedImage img) {
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) return null;
        int w = img.getWidth();
        int frames = Math.max(1, img.getHeight() / w);
        int frameH = img.getHeight() / frames;
        int actualWidth = 1;
        outer:
        for (int x = w - 1; x >= 0; x--) {
            for (int y = 0; y < frameH; y++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) != 0) {
                    actualWidth = x + 1;
                    break outer;
                }
            }
        }
        float scale = (float) HUD_ITEM_HEIGHT / (float) frameH;
        int advance = (int) (0.5D + (double) ((float) actualWidth * scale)) + 1;
        return new ClientTextureRef("minecraft:" + relativePath + ".png", frames, advance);
    }

    private static ClientTextureRef toClientTextureRef(String relativePath, byte[] png) {
        if (png == null) return null;
        try {
            return toClientTextureRef(relativePath, ImageIO.read(new ByteArrayInputStream(png)));
        } catch (IOException e) {
            return null;
        }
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

    public static void writeHudCache(Path target, Map<String, ClientTextureRef> refs) throws IOException {
        Files.createDirectories(target.getParent());
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
            out.writeInt(HUD_CACHE_MAGIC);
            out.writeInt(refs.size());
            for (Map.Entry<String, ClientTextureRef> entry : refs.entrySet()) {
                out.writeUTF(entry.getKey());
                out.writeUTF(entry.getValue().clientFile());
                out.writeInt(entry.getValue().frames());
                out.writeInt(entry.getValue().advanceAt14());
            }
        }
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public static Map<String, ClientTextureRef> readHudCache(Path source) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(source)))) {
            if (in.readInt() != HUD_CACHE_MAGIC) throw new IOException("Encabezado de caché HUD inválido");
            int count = in.readInt();
            if (count < 0 || count > 10_000) throw new IOException("Cantidad de referencias HUD fuera de rango: " + count);
            Map<String, ClientTextureRef> refs = new LinkedHashMap<>(count);
            for (int i = 0; i < count; i++) {
                refs.put(in.readUTF(), new ClientTextureRef(in.readUTF(), in.readInt(), in.readInt()));
            }
            return refs;
        }
    }
}
