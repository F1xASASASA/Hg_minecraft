package net.cubo.hg.config;

import net.cubo.hg.HgPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HgConfig {

    public record BorderStage(int at, int size, int duration) {}

    public record LootEntry(Material material, int weight, int min, int max, int damage) {
        public LootEntry(Material material, int weight, int min, int max) {
            this(material, weight, min, max, 0);
        }
    }

    public record ChestPos(int x, int y, int z, String material, String blockData) {
        public Location toLocation(World w) { return new Location(w, x, y, z); }
        public Material mat() {
            if (material == null || material.isBlank()) return Material.CHEST;
            Material m = Material.matchMaterial(material);
            return m != null ? m : Material.CHEST;
        }
    }

    public record Lift(int x1, int y1, int z1, int x2, int y2, int z2, int level) {
        public boolean contains(Location l) {
            int x = l.getBlockX(), y = l.getBlockY(), z = l.getBlockZ();
            return x >= Math.min(x1, x2) && x <= Math.max(x1, x2)
                && y >= Math.min(y1, y2) && y <= Math.max(y1, y2)
                && z >= Math.min(z1, z2) && z <= Math.max(z1, z2);
        }
    }

    private final HgPlugin plugin;
    private World world;

    private Location lobby;
    private Location center;
    private int teamCount;
    private int minPlayers;

    private int lobbyTime;
    private int cageTime;
    private int pvpTime;
    private int endingTime;

    private int overtimeDamageIntervalTicks;
    private double overtimeDamageAmount;

    private int borderStartSize;
    private List<BorderStage> borderStages = new ArrayList<>();

    private final Map<Integer, Location> spawns = new HashMap<>();
    private final List<ChestPos> chestsCenter = new ArrayList<>();
    private final List<ChestPos> chestsSpread = new ArrayList<>();
    private double chestsSpreadFraction;
    private final List<LootEntry> loot = new ArrayList<>();
    private final List<Lift> lifts = new ArrayList<>();
    private final List<Lift> killzones = new ArrayList<>();

    private String theme;
    private float themeVolume;

    public HgConfig(HgPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    @SuppressWarnings("unchecked")
    public void reload() {
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        boolean dirty = false;
        if (!cfg.contains("timings.cage-time"))           { cfg.set("timings.cage-time", 20); dirty = true; }
        if (!cfg.contains("timings.pvp-time"))            { cfg.set("timings.pvp-time", 45); dirty = true; }
        if (!cfg.contains("overtime.damage-interval-ticks")) { cfg.set("overtime.damage-interval-ticks", 40); dirty = true; }
        if (!cfg.contains("overtime.damage-amount"))      { cfg.set("overtime.damage-amount", 1.0); dirty = true; }
        if (!cfg.contains("border.stages")) {

            java.util.List<java.util.Map<String, Object>> def = new ArrayList<>();
            def.add(java.util.Map.of("at", 59,  "size", 100, "duration", 90));
            def.add(java.util.Map.of("at", 180, "size", 30,  "duration", 60));
            def.add(java.util.Map.of("at", 280, "size", 5,   "duration", 20));
            cfg.set("border.stages", def);
            dirty = true;
        }
        if (!cfg.contains("chests-center"))         { cfg.set("chests-center", new ArrayList<>()); dirty = true; }
        if (!cfg.contains("chests-spread"))         { cfg.set("chests-spread", new ArrayList<>()); dirty = true; }
        if (!cfg.contains("chests-spread-fraction")){ cfg.set("chests-spread-fraction", 0.5); dirty = true; }
        if (!cfg.contains("lifts"))                 { cfg.set("lifts", new ArrayList<>()); dirty = true; }
        if (!cfg.contains("killzones"))             { cfg.set("killzones", new ArrayList<>()); dirty = true; }
        if (!cfg.contains("theme"))                 { cfg.set("theme", "fast_hunger_games:theme"); dirty = true; }
        if (!cfg.contains("theme-volume"))          { cfg.set("theme-volume", 1.0); dirty = true; }

        if (cfg.contains("chests")) {
            List<?> old = cfg.getList("chests");
            if (old != null && !old.isEmpty()) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> spread = (List<Map<String, Object>>) cfg.getList("chests-spread");
                if (spread == null) spread = new ArrayList<>();
                for (Object o : old) {
                    if (o instanceof Map<?, ?> m) {
                        Map<String, Object> e = new HashMap<>();
                        e.put("x", m.get("x"));
                        e.put("y", m.get("y"));
                        e.put("z", m.get("z"));
                        e.put("material", "CHEST");
                        spread.add(e);
                    }
                }
                cfg.set("chests-spread", spread);
            }
            cfg.set("chests", null);
            dirty = true;
        }

        if (cfg.contains("timings.grace"))            { cfg.set("timings.grace", null); dirty = true; }
        if (cfg.contains("timings.border-start-at"))  { cfg.set("timings.border-start-at", null); dirty = true; }
        if (cfg.contains("timings.border-duration")) { cfg.set("timings.border-duration", null); dirty = true; }
        if (cfg.contains("border.end-size"))          { cfg.set("border.end-size", null); dirty = true; }
        if (dirty) plugin.saveConfig();

        String worldName = cfg.getString("world", "world");
        this.world = Bukkit.getWorld(worldName);
        if (world == null && !Bukkit.getWorlds().isEmpty()) {
            world = Bukkit.getWorlds().get(0);
            plugin.getLogger().warning("Мир '" + worldName + "' не найден, использую '" + world.getName() + "'");
        }

        this.lobby = loadLoc(cfg, "lobby");
        this.center = loadLoc(cfg, "center");
        this.teamCount = Math.max(2, Math.min(8, cfg.getInt("team-count", 8)));
        this.minPlayers = cfg.getInt("min-players", 2);

        this.lobbyTime = cfg.getInt("timings.lobby", 30);
        this.cageTime = cfg.getInt("timings.cage-time", 20);
        this.pvpTime = cfg.getInt("timings.pvp-time", 45);
        this.endingTime = cfg.getInt("timings.ending", 15);

        this.overtimeDamageIntervalTicks = cfg.getInt("overtime.damage-interval-ticks", 40);
        this.overtimeDamageAmount = cfg.getDouble("overtime.damage-amount", 1.0);

        this.borderStartSize = cfg.getInt("border.start-size", 500);
        this.borderStages.clear();
        List<?> stages = cfg.getList("border.stages");
        if (stages != null) {
            for (Object o : stages) {
                if (!(o instanceof Map<?, ?> m)) continue;
                int at = num(m.get("at"), 60);
                int size = num(m.get("size"), 100);
                int duration = num(m.get("duration"), 30);
                borderStages.add(new BorderStage(at, size, duration));
            }

            borderStages.sort((a, b) -> Integer.compare(a.at(), b.at()));
        }

        spawns.clear();
        for (int i = 1; i <= 8; i++) {
            Location l = loadLoc(cfg, "spawns.team-" + i);
            if (l != null) spawns.put(i, l);
        }

        chestsCenter.clear();
        readChestList(cfg, "chests-center", chestsCenter);
        chestsSpread.clear();
        readChestList(cfg, "chests-spread", chestsSpread);

        double frac = cfg.getDouble("chests-spread-fraction", 0.5);
        this.chestsSpreadFraction = Math.max(0.0, Math.min(1.0, frac));

        loot.clear();
        List<?> lt = cfg.getList("loot");
        if (lt != null) {
            for (Object o : lt) {
                if (!(o instanceof Map<?, ?> m)) continue;
                String matName = String.valueOf(m.get("material"));
                Material mat = Material.matchMaterial(matName);
                if (mat == null) {
                    plugin.getLogger().warning("Неизвестный материал в loot: " + matName);
                    continue;
                }
                int w = num(m.get("weight"), 1);
                int mn = num(m.get("min"), 1);
                int mx = num(m.get("max"), 1);
                int dmg = num(m.get("damage"), 0);
                loot.add(new LootEntry(mat, w, mn, mx, dmg));
            }
        }

        lifts.clear();
        readZoneList(cfg, "lifts", lifts);

        killzones.clear();
        readZoneList(cfg, "killzones", killzones);

        this.theme = cfg.getString("theme", "fast_hunger_games:theme");
        double v = cfg.getDouble("theme-volume", 1.0);
        this.themeVolume = (float) Math.max(0.0, Math.min(1.0, v));
    }

    private void readZoneList(FileConfiguration cfg, String key, List<Lift> dst) {
        List<?> lf = cfg.getList(key);
        if (lf == null) return;
        for (Object o : lf) {
            if (!(o instanceof Map<?, ?> m)) continue;
            int x1 = num(m.get("x1"), 0), y1 = num(m.get("y1"), 0), z1 = num(m.get("z1"), 0);
            int x2 = num(m.get("x2"), 0), y2 = num(m.get("y2"), 0), z2 = num(m.get("z2"), 0);
            int level = num(m.get("level"), 1);
            dst.add(new Lift(x1, y1, z1, x2, y2, z2, level));
        }
    }

    private int num(Object o, int def) {
        if (o instanceof Number n) return n.intValue();
        return def;
    }

    private Location loadLoc(FileConfiguration cfg, String path) {
        ConfigurationSection s = cfg.getConfigurationSection(path);
        if (s == null) {

            Object raw = cfg.get(path);
            if (raw instanceof Map<?, ?> m) {
                double x = nuD(m.get("x"));
                double y = nuD(m.get("y"));
                double z = nuD(m.get("z"));
                float yaw = (float) nuD(m.get("yaw"));
                float pitch = (float) nuD(m.get("pitch"));
                return new Location(world, x, y, z, yaw, pitch);
            }
            return null;
        }
        return new Location(world,
                s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                (float) s.getDouble("yaw", 0), (float) s.getDouble("pitch", 0));
    }

    private double nuD(Object o) {
        if (o instanceof Number n) return n.doubleValue();
        return 0;
    }

    public void setLobby(Location l) {
        FileConfiguration cfg = plugin.getConfig();
        cfg.set("lobby.x", l.getX());
        cfg.set("lobby.y", l.getY());
        cfg.set("lobby.z", l.getZ());
        cfg.set("lobby.yaw", l.getYaw());
        cfg.set("lobby.pitch", l.getPitch());
        plugin.saveConfig();
        reload();
    }

    public void setCenter(Location l) {
        FileConfiguration cfg = plugin.getConfig();
        cfg.set("center.x", l.getX());
        cfg.set("center.y", l.getY());
        cfg.set("center.z", l.getZ());
        plugin.saveConfig();
        reload();
    }

    public void setSpawn(int team, Location l) {
        FileConfiguration cfg = plugin.getConfig();
        String path = "spawns.team-" + team;
        cfg.set(path + ".x", l.getX());
        cfg.set(path + ".y", l.getY());
        cfg.set(path + ".z", l.getZ());
        cfg.set(path + ".yaw", l.getYaw());
        cfg.set(path + ".pitch", l.getPitch());
        plugin.saveConfig();
        reload();
    }

    public void addChest(String list, org.bukkit.block.Block block) {
        if (block == null) return;
        String key = list.equalsIgnoreCase("center") ? "chests-center" : "chests-spread";
        FileConfiguration cfg = plugin.getConfig();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> arr = (List<Map<String, Object>>) cfg.getList(key);
        if (arr == null) arr = new ArrayList<>();
        Map<String, Object> e = new HashMap<>();
        Location l = block.getLocation();
        e.put("x", l.getBlockX());
        e.put("y", l.getBlockY());
        e.put("z", l.getBlockZ());
        e.put("material", block.getType().name());

        e.put("blockData", block.getBlockData().getAsString());
        arr.add(e);
        cfg.set(key, arr);
        plugin.saveConfig();
        reload();
    }

    public void clearChests() {
        plugin.getConfig().set("chests-center", new ArrayList<>());
        plugin.getConfig().set("chests-spread", new ArrayList<>());
        plugin.saveConfig();
        reload();
    }

    public void clearChests(String list) {
        String key = list.equalsIgnoreCase("center") ? "chests-center" : "chests-spread";
        plugin.getConfig().set(key, new ArrayList<>());
        plugin.saveConfig();
        reload();
    }

    private void readChestList(FileConfiguration cfg, String key, List<ChestPos> dst) {
        List<?> raw = cfg.getList(key);
        if (raw == null) return;
        for (Object o : raw) {
            if (!(o instanceof Map<?, ?> m)) continue;
            int x = num(m.get("x"), 0);
            int y = num(m.get("y"), 0);
            int z = num(m.get("z"), 0);
            String mat = m.get("material") instanceof String ? (String) m.get("material") : null;
            String bd  = m.get("blockData") instanceof String ? (String) m.get("blockData") : null;
            dst.add(new ChestPos(x, y, z, mat, bd));
        }
    }

    public void addLootItem(Material m, int weight, int min, int max, int damage) {
        FileConfiguration cfg = plugin.getConfig();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list = (List<Map<String, Object>>) cfg.getList("loot");
        if (list == null) list = new ArrayList<>();
        Map<String, Object> e = new HashMap<>();
        e.put("material", m.name());
        e.put("weight", weight);
        e.put("min", min);
        e.put("max", max);
        if (damage > 0) e.put("damage", damage);
        list.add(e);
        cfg.set("loot", list);
        plugin.saveConfig();
        reload();
    }

    public void clearLoot() {
        plugin.getConfig().set("loot", new ArrayList<>());
        plugin.saveConfig();
        reload();
    }

    public void addLift(int x1, int y1, int z1, int x2, int y2, int z2, int level) {
        FileConfiguration cfg = plugin.getConfig();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list = (List<Map<String, Object>>) cfg.getList("lifts");
        if (list == null) list = new ArrayList<>();
        Map<String, Object> e = new HashMap<>();
        e.put("x1", x1); e.put("y1", y1); e.put("z1", z1);
        e.put("x2", x2); e.put("y2", y2); e.put("z2", z2);
        e.put("level", level);
        list.add(e);
        cfg.set("lifts", list);
        plugin.saveConfig();
        reload();
    }

    public void clearLifts() {
        plugin.getConfig().set("lifts", new ArrayList<>());
        plugin.saveConfig();
        reload();
    }

    public void addKillzone(int x1, int y1, int z1, int x2, int y2, int z2) {
        FileConfiguration cfg = plugin.getConfig();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list = (List<Map<String, Object>>) cfg.getList("killzones");
        if (list == null) list = new ArrayList<>();
        Map<String, Object> e = new HashMap<>();
        e.put("x1", x1); e.put("y1", y1); e.put("z1", z1);
        e.put("x2", x2); e.put("y2", y2); e.put("z2", z2);
        list.add(e);
        cfg.set("killzones", list);
        plugin.saveConfig();
        reload();
    }

    public void clearKillzones() {
        plugin.getConfig().set("killzones", new ArrayList<>());
        plugin.saveConfig();
        reload();
    }

    public World world() { return world; }
    public Location lobby() { return lobby == null ? null : lobby.clone(); }
    public Location center() { return center == null ? null : center.clone(); }
    public int teamCount() { return teamCount; }
    public int minPlayers() { return minPlayers; }

    public int lobbyTime() { return lobbyTime; }
    public int cageTime() { return cageTime; }
    public int pvpTime() { return pvpTime; }
    public int endingTime() { return endingTime; }

    public int overtimeDamageIntervalTicks() { return overtimeDamageIntervalTicks; }
    public double overtimeDamageAmount() { return overtimeDamageAmount; }

    public int borderStartSize() { return borderStartSize; }
    public List<BorderStage> borderStages() { return borderStages; }

    public int overtimeAt() {
        if (borderStages.isEmpty()) return Integer.MAX_VALUE;
        BorderStage last = borderStages.get(borderStages.size() - 1);
        return last.at() + last.duration();
    }

    public Location spawn(int team) {
        Location l = spawns.get(team);
        return l == null ? null : l.clone();
    }
    public Map<Integer, Location> allSpawns() { return spawns; }

    public List<ChestPos> chestsCenter() { return chestsCenter; }
    public List<ChestPos> chestsSpread() { return chestsSpread; }
    public double chestsSpreadFraction() { return chestsSpreadFraction; }
    public List<Lift> lifts() { return lifts; }
    public List<Lift> killzones() { return killzones; }
    public String theme() { return theme; }
    public float themeVolume() { return themeVolume; }
    public List<LootEntry> loot() { return loot; }
}
