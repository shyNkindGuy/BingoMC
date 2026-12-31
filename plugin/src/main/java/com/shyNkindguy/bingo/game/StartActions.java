package com.shyNkindguy.bingo.game;

import com.shyNkindguy.bingo.adapter.Keys;
import com.shyNkindguy.bingo.core.game.ScatterPlanner;
import com.shyNkindguy.bingo.core.game.StartRules;
import com.shyNkindguy.bingo.core.team.Team;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

// Lo que pasa con el mundo y los jugadores al empezar, según config.yml: vaciar inventarios y preparar el
// estado vital (vida, hambre, XP, efectos, modo supervivencia), poner de día y despejar el clima, repartir a
// los equipos alrededor del spawn del mundo principal (fijando ahí su punto de reaparición), poner el borde y
// dar el kit al "¡YA!". Quien entra con la partida empezada recibe lo mismo.
public class StartActions {
    private static final int SAFE_TRIES = 8;
    private static final long DAWN_TICKS = 1000L;

    public record Snapshot(Location origin, GameMode gameMode, Location respawn) {
    }

    private final BingoGame game;
    private final Map<String, Location> spawns = new HashMap<>();       // equipo → dónde arrancó
    private final Map<UUID, Snapshot> snapshots = new LinkedHashMap<>(); // jugador → estado antes de empezar
    private final Random random = new Random();
    private World borderWorld;
    private double previousBorderSize;
    private Location previousBorderCenter;

    public StartActions(BingoGame game) {
        this.game = game;
    }

    // Al repartir las cartillas, antes de dar los mapas.
    public void prepare() {
        StartRules rules = game.getSettings().start();
        spawns.clear();
        snapshots.clear();
        for (Player player : game.playersInGame()) {
            snapshots.put(player.getUniqueId(),
                    new Snapshot(player.getLocation(), player.getGameMode(), player.getRespawnLocation()));
        }
        if (rules.clearInventory()) game.playersInGame().forEach(StartActions::prepareVitalState);

        World world = Bukkit.getWorlds().get(0);
        if (rules.clearInventory() || rules.scatterRadius() > 0) {
            world.setTime(DAWN_TICKS);
            world.setStorm(false);
            world.setThundering(false);
        }
        Location center = world.getSpawnLocation();
        if (rules.scatterRadius() > 0) {
            List<Team> teams = new ArrayList<>(game.teamCards().keySet());
            List<ScatterPlanner.Offset> offsets = ScatterPlanner.positions(teams.size(), rules.scatterRadius(), random);
            for (int i = 0; i < teams.size(); i++) {
                Location spot = safeSpot(world, center, offsets.get(i));
                spawns.put(teams.get(i).id(), spot);
                for (Player member : membersOf(teams.get(i))) {
                    member.teleport(spot);
                    member.setRespawnLocation(spot, true);
                }
            }
        }
        if (rules.borderSize() > 0) {
            WorldBorder border = world.getWorldBorder();
            borderWorld = world;
            previousBorderSize = border.getSize();
            previousBorderCenter = border.getCenter();
            border.setCenter(center);
            border.setSize(rules.borderSize());
        }
    }

    // Al "¡YA!".
    public void giveKits() {
        game.playersInGame().forEach(this::giveKit);
    }

    // Quien entra con la partida empezada, antes de darle el mapa: estado vital, lugar de su equipo y, si ya
    // arrancó, el kit.
    public void joinLate(Player player) {
        StartRules rules = game.getSettings().start();
        snapshots.putIfAbsent(player.getUniqueId(),
                new Snapshot(player.getLocation(), player.getGameMode(), player.getRespawnLocation()));
        if (rules.clearInventory()) prepareVitalState(player);
        Optional<Team> team = game.teamInGame(player);
        if (rules.scatterRadius() > 0 && team.isPresent()) {
            World world = Bukkit.getWorlds().get(0);
            Location spot = spawns.computeIfAbsent(team.get().id(), id -> safeSpot(world, world.getSpawnLocation(),
                    ScatterPlanner.extra(rules.scatterRadius(), random)));
            player.teleport(spot);
            player.setRespawnLocation(spot, true);
        }
        if (game.isRunning()) giveKit(player);
    }

    // El punto donde arrancó el equipo del jugador (vacío si no hubo dispersión).
    public Optional<Location> teamSpawn(Player player) {
        return game.teamInGame(player).map(team -> spawns.get(team.id()));
    }

    // Estado previo de cada jugador cuando empezó la partida (o cuando entró, si llegó tarde).
    public Map<UUID, Snapshot> snapshots() {
        return Map.copyOf(snapshots);
    }

    public Map<UUID, Location> origins() {
        Map<UUID, Location> result = new LinkedHashMap<>();
        snapshots.forEach((id, snapshot) -> result.put(id, snapshot.origin()));
        return Map.copyOf(result);
    }

    // Al terminar: el borde de antes.
    public void restore() {
        if (borderWorld == null) return;
        WorldBorder border = borderWorld.getWorldBorder();
        border.setCenter(previousBorderCenter);
        border.setSize(previousBorderSize);
        borderWorld = null;
    }

    private static void prepareVitalState(Player player) {
        player.setItemOnCursor(null);
        player.getInventory().clear();
        player.setGameMode(GameMode.SURVIVAL);
        healAndCalm(player);
        player.setExp(0.0f);
        player.setLevel(0);
        player.setTotalExperience(0);
    }

    static void healAndCalm(Player player) {
        AttributeInstance maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        player.setHealth(maxHealth != null ? maxHealth.getValue() : 20.0);
        player.setFoodLevel(20);
        player.setSaturation(5.0f);
        player.setExhaustion(0.0f);
        player.setFireTicks(0);
        player.setFallDistance(0.0f);
        for (PotionEffect effect : List.copyOf(player.getActivePotionEffects())) {
            player.removePotionEffect(effect.getType());
        }
    }

    private void giveKit(Player player) {
        for (StartRules.KitItem kitItem : game.getSettings().start().kit()) {
            Material material = Keys.toMaterial(kitItem.item());
            if (material == null) continue; // CatalogService ya avisó al cargar
            for (ItemStack leftover : player.getInventory().addItem(new ItemStack(material, kitItem.amount())).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }
    }

    private List<Player> membersOf(Team team) {
        List<Player> members = new ArrayList<>();
        game.getTeams().members(team).forEach(id -> {
            Player player = Bukkit.getPlayer(id);
            if (player != null) members.add(player);
        });
        return members;
    }

    // Arriba del bloque más alto en ese punto; si es agua o lava, unos chunks más allá.
    private static Location safeSpot(World world, Location center, ScatterPlanner.Offset offset) {
        int x = center.getBlockX() + offset.x();
        int z = center.getBlockZ() + offset.z();
        for (int i = 0; i < SAFE_TRIES; i++) {
            Block top = world.getHighestBlockAt(x + i * 16, z);
            if (!top.isLiquid()) return top.getLocation().add(0.5, 1, 0.5);
        }
        return world.getHighestBlockAt(x, z).getLocation().add(0.5, 1, 0.5);
    }
}
