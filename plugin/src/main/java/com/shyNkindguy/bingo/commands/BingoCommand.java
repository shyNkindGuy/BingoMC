package com.shyNkindguy.bingo.commands;

import com.shyNkindguy.bingo.config.CatalogService;
import com.shyNkindguy.bingo.core.catalog.Catalog;
import com.shyNkindguy.bingo.core.catalog.CatalogException;
import com.shyNkindguy.bingo.core.game.GameConfig;
import com.shyNkindguy.bingo.core.game.GameSettings;
import com.shyNkindguy.bingo.core.game.StartRequest;
import com.shyNkindguy.bingo.core.hud.HudMode;
import com.shyNkindguy.bingo.core.item.SpecialItem;
import com.shyNkindguy.bingo.core.stats.PlayerStats;
import com.shyNkindguy.bingo.core.stats.Ranking;
import com.shyNkindguy.bingo.core.status.ItemSet;
import com.shyNkindguy.bingo.core.task.Task;
import com.shyNkindguy.bingo.game.BingoGame;
import com.shyNkindguy.bingo.items.SpecialItems;
import com.shyNkindguy.bingo.storage.StatsService;
import com.shyNkindguy.bingo.ui.AchievementMenu;
import com.shyNkindguy.bingo.ui.BingoMapManager;
import com.shyNkindguy.bingo.ui.BingoScoreBoard;
import com.shyNkindguy.bingo.ui.CardMenu;
import com.shyNkindguy.bingo.ui.GameBossBar;
import com.shyNkindguy.bingo.ui.Texts;
import com.shyNkindguy.bingo.ui.hud.HudService;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

public class BingoCommand implements CommandExecutor, TabCompleter {
    private static final String ADMIN_PERMISSION = "bingo.admin";
    private static final List<String> ADMIN_SUBCOMMANDS = List.of("start", "stop", "pause", "hud", "map", "card", "stats", "top", "logros", "item", "conjunto",
            "reload", "team");
    private static final List<String> PLAYER_SUBCOMMANDS = List.of("hud", "map", "card", "stats", "top", "logros", "team");
    private static final int TOP_SIZE = 10;
    private static final Locale SPANISH = Locale.forLanguageTag("es");

    private final BingoGame game;
    private final BingoScoreBoard scoreboard;
    private final BingoMapManager mapManager;
    private final HudService hudService;
    private final CatalogService catalogs;
    private final StatsService stats;
    private final SpecialItems specialItems;
    private final TeamCommand teams;

    public BingoCommand(BingoGame game, BingoScoreBoard scoreboard, BingoMapManager mapManager, HudService hudService,
                        CatalogService catalogs, StatsService stats, SpecialItems specialItems){
        this.game = game; this.scoreboard = scoreboard; this.mapManager = mapManager;
        this.hudService = hudService; this.catalogs = catalogs;
        this.stats = stats; this.specialItems = specialItems;
        this.teams = new TeamCommand(game, ADMIN_PERMISSION);
    }


    @Override

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args)
    {
        if (args.length == 0) {
            sender.sendMessage(Texts.get("comando.uso"));
            return true;
        }
        String subcommand = args[0].toLowerCase(Locale.ROOT);
        if (subcommand.equals("team")) {
            teams.run(sender, args);
            return true;
        }
        if (subcommand.equals("hud")) {
            changeHud(sender, args);
            return true;
        }
        if (subcommand.equals("item")) {
            giveItem(sender, args);
            return true;
        }
        if (subcommand.equals("conjunto")) {
            giveSet(sender, args);
            return true;
        }
        if (subcommand.equals("top") && args.length <= 2) {
            showTop(sender, args);
            return true;
        }
        if (subcommand.equals("stats") && args.length <= 2) {
            showStats(sender, args);
            return true;
        }
        if (!subcommand.equals("start") && args.length != 1) {
            sender.sendMessage(Texts.get("comando.uso"));
            return true;
        }
        switch (subcommand) {
            case "start" -> start(sender, args);
            case "stop" -> stop(sender);
            case "pause", "pausa" -> pause(sender);
            case "map" -> giveMap(sender);
            case "card", "cartilla" -> openCard(sender);
            case "logros", "achievements" -> openAchievements(sender);
            case "reload" -> reload(sender);
            default -> sender.sendMessage(Texts.get("comando.uso"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean admin = sender.hasPermission(ADMIN_PERMISSION);
        if (args.length == 1) {
            return matching(admin ? ADMIN_SUBCOMMANDS : PLAYER_SUBCOMMANDS, args[0]);
        }
        if (args[0].equalsIgnoreCase("team")) {
            return teams.complete(args);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("hud")) {
            return matching(HudMode.keys(), args[1]);
        }
        if ((args[0].equalsIgnoreCase("item") || args[0].equalsIgnoreCase("conjunto")) && admin) {
            if (args.length == 2) {
                return matching(args[0].equalsIgnoreCase("item") ? specialItems.ids() : specialItems.setIds(), args[1]);
            }
            if (args.length == 3) {
                return matching(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[2]);
            }
            return List.of();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("top")) {
            return matching(Ranking.Metric.keys(), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("stats")) {
            return matching(stats.book().names(), args[1]);
        }
        if (admin && args[0].equalsIgnoreCase("start")) {
            return StartRequest.suggestions(catalogs.get(), catalogs.gameConfig(), args);
        }
        return List.of();
    }

    static List<String> matching(List<String> options, String typed) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

    // /bingo start [perfil] [cartilla] [semilla]: en cualquier orden. Sin perfil usa la base de config.yml;
    // sin cartilla, la del perfil/config.yml o la por defecto de cards.yml; sin semilla, una al azar que se
    // anuncia para poder repetir la partida.
    private void start(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage(Texts.get("comando.sin_permiso_iniciar"));
            return;
        }
        if (game.inGame()) {
            sender.sendMessage(Texts.get("inicio.ya_en_curso"));
            return;
        }
        if (Bukkit.getOnlinePlayers().isEmpty()) {
            sender.sendMessage(Texts.get("inicio.sin_jugadores"));
            return;
        }

        Catalog catalog = catalogs.get();
        GameConfig config = catalogs.gameConfig();
        StartRequest.Outcome.Ready ready;
        switch (StartRequest.resolve(catalog, config, args)) {
            case StartRequest.Outcome.UnknownOption unknown -> {
                if (config.profiles().isEmpty()) {
                    sender.sendMessage(Texts.get("inicio.cartilla_no_existe", "cartilla", unknown.token(),
                            "cartillas", String.join(", ", catalog.cards().keySet())));
                } else {
                    sender.sendMessage(Texts.get("inicio.opcion_no_existe", "valor", unknown.token(),
                            "perfiles", String.join(", ", config.profiles().keySet()),
                            "cartillas", String.join(", ", catalog.cards().keySet())));
                }
                return;
            }
            case StartRequest.Outcome.DuplicateOption dup -> {
                sender.sendMessage(Texts.get("inicio.opcion_repetida", "que", dup.kind()));
                return;
            }
            case StartRequest.Outcome.Ready resolved -> ready = resolved;
        }

        String cardName = ready.cardName();
        long usedSeed = ready.seed() != null ? ready.seed() : ThreadLocalRandom.current().nextInt(1_000_000);

        List<Task> tasks;
        try {
            tasks = catalog.generate(cardName, new Random(usedSeed), catalogs::isAvailable);
        } catch (CatalogException e) {
            sender.sendMessage(Texts.get("inicio.error", "error", e.getMessage()));
            return;
        }
        GameSettings used = ready.settings().withSeed(usedSeed);
        int size = catalog.cards().get(cardName).size();
        String problem = used.mode().problemWith(size);
        if (problem != null) {
            sender.sendMessage(Texts.get("inicio.modo_imposible", "modo", used.mode().description(),
                    "cartilla", cardName, "problema", problem));
            return;
        }
        String duration = used.durationMinutes() == 0 ? Texts.get("inicio.sin_limite")
                : Texts.get("inicio.minutos", "minutos", used.durationMinutes());
        String profileLabel = ready.profile() == null ? "" : Texts.get("inicio.perfil", "perfil", ready.profile());
        Bukkit.broadcastMessage(Texts.get("inicio.anuncio"));
        Bukkit.broadcastMessage(Texts.get("inicio.detalle", "perfil", profileLabel, "cartilla", cardName, "lado", size,
                "semilla", usedSeed, "modo", used.mode().description(), "duracion", duration,
                "pvp", used.pvp() ? "" : Texts.get("inicio.sin_pvp")));
        if (ready.profile() == null && !config.profiles().isEmpty()
                && used.start().scatterRadius() == 0 && !used.start().clearInventory()) {
            sender.sendMessage(Texts.get("inicio.aviso_sin_perfil",
                    "perfiles", String.join(", ", config.profiles().keySet())));
        }
        if (!game.start(Bukkit.getOnlinePlayers(), tasks, used)) {
            sender.sendMessage(Texts.get("inicio.no_se_pudo"));
            return;
        }
        for (Player p : Bukkit.getOnlinePlayers()){
            hudService.deliverCard(p);
            scoreboard.show(p);
        }
    }

    private void stop(CommandSender sender) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage(Texts.get("comando.sin_permiso_detener"));
            return;
        }
        if (!game.stop(sender.getName())) {
            sender.sendMessage(Texts.get("partida.no_hay"));
        }
    }

    private void pause(CommandSender sender) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage(Texts.get("comando.sin_permiso_pausar"));
            return;
        }
        if (!game.togglePause(sender.getName())) {
            sender.sendMessage(Texts.get("pausa.no_se_puede"));
            return;
        }
        scoreboard.updateAll();
    }

    // Vuelve a leer cards.yml y tasks/*.yml. Con un error, avisa dónde y sigue el catálogo anterior.
    private void reload(CommandSender sender) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage(Texts.get("comando.sin_permiso_recargar"));
            return;
        }
        try {
            List<String> summary = catalogs.reload();
            hudService.reloadAndStart();
            sender.sendMessage(Texts.get("recarga.ok"));
            summary.forEach(line -> sender.sendMessage(Texts.get("recarga.linea", "linea", line)));
            if (game.inGame()) {
                sender.sendMessage(Texts.get("recarga.partida_en_curso"));
            }
        } catch (CatalogException e) {
            sender.sendMessage(Texts.get("recarga.error", "error", e.getMessage()));
            sender.sendMessage(Texts.get("recarga.sigue"));
        }
    }

    // /bingo item <id> [jugador]: un ítem especial de items.yml (para probarlos o repartirlos a mano).
    private void giveItem(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage(Texts.get("comando.sin_permiso_items"));
            return;
        }
        String ids = String.join(", ", specialItems.ids());
        if (specialItems.all().isEmpty()) {
            sender.sendMessage(Texts.get("especiales.ninguno"));
            return;
        }
        if (args.length < 2 || args.length > 3) {
            sender.sendMessage(Texts.get("especiales.uso", "items", ids));
            return;
        }
        Optional<SpecialItem> item = specialItems.find(args[1].toLowerCase(Locale.ROOT));
        if (item.isEmpty()) {
            sender.sendMessage(Texts.get("especiales.no_existe", "item", args[1], "items", ids));
            return;
        }
        Player target = target(sender, args, Texts.get("especiales.uso", "items", ids));
        if (target == null) return;
        specialItems.give(target, item.get());
        sender.sendMessage(Texts.get("especiales.dado", "item", SpecialItems.displayName(item.get()), "jugador", target.getName()));
    }

    // /bingo conjunto <id> [jugador]: todas las piezas de un conjunto de sets.yml.
    private void giveSet(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage(Texts.get("comando.sin_permiso_items"));
            return;
        }
        String ids = String.join(", ", specialItems.setIds());
        if (specialItems.sets().isEmpty()) {
            sender.sendMessage(Texts.get("conjuntos.ninguno"));
            return;
        }
        if (args.length < 2 || args.length > 3) {
            sender.sendMessage(Texts.get("conjuntos.uso", "conjuntos", ids));
            return;
        }
        Optional<ItemSet> set = specialItems.findSet(args[1].toLowerCase(Locale.ROOT));
        if (set.isEmpty()) {
            sender.sendMessage(Texts.get("conjuntos.no_existe", "conjunto", args[1], "conjuntos", ids));
            return;
        }
        Player target = target(sender, args, Texts.get("conjuntos.uso", "conjuntos", ids));
        if (target == null) return;
        for (int i = 0; i < set.get().pieces().size(); i++) specialItems.give(target, specialItems.createPiece(set.get(), i));
        sender.sendMessage(Texts.get("conjuntos.dado", "conjunto", set.get().name(), "jugador", target.getName()));
    }

    // El jugador de args[2] (conectado) o, sin él, quien manda el comando; null (y avisa) si no hay.
    private static Player target(CommandSender sender, String[] args, String usage) {
        if (args.length == 3) {
            Player target = Bukkit.getPlayerExact(args[2]);
            if (target == null) sender.sendMessage(Texts.get("especiales.no_conectado", "jugador", args[2]));
            return target;
        }
        if (sender instanceof Player player) return player;
        sender.sendMessage(usage);
        return null;
    }

    // /bingo top [victorias|partidas|casillas|tiempo]: los 10 mejores (por defecto, por victorias).
    private void showTop(CommandSender sender, String[] args) {
        Optional<Ranking.Metric> metric = args.length == 2 ? Ranking.Metric.parse(args[1]) : Optional.of(Ranking.Metric.WINS);
        if (metric.isEmpty()) {
            sender.sendMessage(Texts.get("top.no_existe", "metrica", args[1], "metricas", String.join(", ", Ranking.Metric.keys())));
            return;
        }
        topLines(Ranking.top(stats.book().snapshot(), metric.get(), TOP_SIZE), metric.get()).forEach(sender::sendMessage);
    }

    static List<String> topLines(List<Ranking.Entry> top, Ranking.Metric metric) {
        if (top.isEmpty()) return List.of(Texts.get("top.vacio"));
        List<String> lines = new ArrayList<>();
        lines.add(Texts.get("top.titulo", "metrica", Texts.get("top." + metric.key())));
        for (Ranking.Entry entry : top) {
            int value = metric.value(entry.stats());
            lines.add(Texts.get("top.linea", "puesto", entry.position(), "jugador", entry.stats().name(),
                    "valor", metric == Ranking.Metric.FASTEST ? GameBossBar.clock(value) : String.valueOf(value)));
        }
        return lines;
    }

    // /bingo stats [jugador]: las suyas o las de otro (también de alguien desconectado, por nombre).
    private void showStats(CommandSender sender, String[] args) {
        String who;
        Optional<PlayerStats> found;
        if (args.length == 2) {
            who = args[1];
            found = stats.book().findByName(who);
        } else if (sender instanceof Player player) {
            who = player.getName();
            found = stats.book().get(player.getUniqueId().toString());
        } else {
            sender.sendMessage(Texts.get("estadisticas.uso_consola"));
            return;
        }
        if (found.isEmpty() || found.get().games() == 0) {
            sender.sendMessage(Texts.get("estadisticas.sin_datos", "jugador", who));
            return;
        }
        statsLines(found.get()).forEach(sender::sendMessage);
    }

    static List<String> statsLines(PlayerStats player) {
        List<String> lines = new ArrayList<>();
        lines.add(Texts.get("estadisticas.titulo", "jugador", player.name()));
        lines.add(Texts.get("estadisticas.partidas", "partidas", player.games(), "victorias", player.wins(),
                "porcentaje", player.winPercent()));
        lines.add(Texts.get("estadisticas.casillas", "casillas", player.cells(),
                "promedio", String.format(SPANISH, "%.1f", player.cellsPerGame())));
        lines.add(player.hasWon()
                ? Texts.get("estadisticas.mejor_tiempo", "tiempo", GameBossBar.clock(player.bestWinSeconds()))
                : Texts.get("estadisticas.sin_victorias"));
        return lines;
    }

    private void openAchievements(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Texts.get("comando.solo_jugador"));
            return;
        }
        PlayerStats mine = stats.book().get(player.getUniqueId().toString()).orElse(PlayerStats.empty(player.getName()));
        AchievementMenu.open(player, catalogs.achievements(), mine);
    }

    private void openCard(CommandSender sender) {
        if (sender instanceof Player player) {
            CardMenu.open(player, game);
        } else {
            sender.sendMessage(Texts.get("comando.solo_jugador"));
        }
    }

    private void giveMap(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Texts.get("comando.solo_jugador"));
            return;
        }
        if (hudService.usesHud(player)) {
            mapManager.giveMapToInventory(player);
        } else {
            mapManager.giveMap(player);
        }
        player.sendMessage(Texts.get("mapa.dado"));
    }

    // /bingo hud [izquierda|derecha|mapa|ocultar]: consulta o cambia dónde ve el jugador su cartilla.
    private void changeHud(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Texts.get("comando.solo_jugador"));
            return;
        }
        if (args.length == 1) {
            player.sendMessage(Texts.get("hud.actual", "modo", hudService.preferenceOf(player).description()));
            return;
        }
        if (args.length != 2) {
            player.sendMessage(Texts.get("hud.uso"));
            return;
        }
        Optional<HudMode> mode = HudMode.parse(args[1]);
        if (mode.isEmpty()) {
            player.sendMessage(Texts.get("hud.uso"));
            return;
        }
        hudService.setMode(player, mode.get());
    }

}
