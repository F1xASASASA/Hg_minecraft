package net.cubo.hg.game;

import net.cubo.hg.HgPlugin;
import net.cubo.hg.arena.BorderManager;
import net.cubo.hg.arena.LootManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;

public class GameManager {

    private final HgPlugin plugin;
    private final BorderManager border;
    private final LootManager loot;
    private final net.cubo.hg.arena.CageManager cages;
    private final net.cubo.hg.arena.LiftManager lifts;
    private final net.cubo.hg.arena.KillzoneManager killzones;

    private String currentTheme = null;

    private GameState state = GameState.IDLE;
    private final Map<UUID, PlayerData> players = new HashMap<>();

    private BukkitTask task;
    private int ticksLeft;
    private int playingSeconds;
    private int playingSubTicks;

    private boolean cagesActive = false;
    private boolean pvpEnabled = false;
    private boolean overtime = false;
    private int overtimeDamageCounter = 0;
    private boolean soloMode = false;

    public GameManager(HgPlugin plugin) {
        this.plugin = plugin;
        this.border = new BorderManager(plugin);
        this.loot = new LootManager(plugin);
        this.cages = new net.cubo.hg.arena.CageManager(plugin);
        this.lifts = new net.cubo.hg.arena.LiftManager(plugin);
        this.killzones = new net.cubo.hg.arena.KillzoneManager(plugin);
    }

    public GameState state() { return state; }
    public boolean isRunning() { return state != GameState.IDLE; }
    public boolean isLobby() { return state == GameState.LOBBY; }
    public boolean isPlaying() { return state == GameState.PLAYING; }
    public boolean isParticipant(Player p) { return players.containsKey(p.getUniqueId()); }
    public LootManager loot() { return loot; }
    public PlayerData data(Player p) { return players.get(p.getUniqueId()); }
    public PlayerData data(UUID u) { return players.get(u); }
    public Collection<PlayerData> all() { return players.values(); }

    public boolean isGrace() { return state == GameState.PLAYING && !pvpEnabled; }

    public boolean startLobby(org.bukkit.command.CommandSender sender) {
        if (state != GameState.IDLE) {
            sender.sendMessage(Component.text("Игра уже идёт.").color(NamedTextColor.RED));
            return false;
        }
        players.clear();
        state = GameState.LOBBY;
        ticksLeft = plugin.cfg().lobbyTime() * 20;
        startTicker();

        World w = plugin.cfg().world();
        w.setDifficulty(org.bukkit.Difficulty.PEACEFUL);
        w.setGameRule(GameRule.KEEP_INVENTORY, true);

        Bukkit.broadcast(Component.text("§6§l⚔ ГОЛОДНЫЕ ИГРЫ ⚔"));
        Bukkit.broadcast(Component.text("§eИспользуй §a/hg join <red|orange|yellow|green|aqua|blue|purple|pink> §eчтобы вступить!"));
        Bukkit.broadcast(Component.text("§eСтарт через §c" + plugin.cfg().lobbyTime() + " §eсек."));

        Location lobby = plugin.cfg().lobby();
        if (lobby != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getGameMode() == GameMode.SPECTATOR) continue;
                p.teleport(lobby);
                prepLobby(p);
            }
        }
        return true;
    }

    public boolean joinTeam(Player p, int team) {
        if (state != GameState.LOBBY) {
            p.sendMessage(Component.text("Сейчас не приём в команды.").color(NamedTextColor.RED));
            return false;
        }
        if (team < 1 || team > plugin.cfg().teamCount()) {
            p.sendMessage(Component.text("Команда должна быть от 1 до " + plugin.cfg().teamCount()).color(NamedTextColor.RED));
            return false;
        }
        PlayerData d = players.get(p.getUniqueId());
        if (d == null) {
            d = new PlayerData(p.getUniqueId());
            players.put(p.getUniqueId(), d);
        }
        d.setTeam(team);
        d.setAlive(true);

        p.showTitle(Title.title(
                Component.text(TeamColors.name(team)).color(TeamColors.color(team))
                        .decoration(TextDecoration.BOLD, true),
                Component.text("Вы в команде").color(NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))
        ));
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.5f);
        Bukkit.broadcast(Component.text("§7→ ").append(p.name())
                .append(Component.text(" в команде ").color(NamedTextColor.GRAY))
                .append(Component.text(TeamColors.name(team)).color(TeamColors.color(team))));
        return true;
    }

    public boolean leaveTeam(Player p) {
        if (state != GameState.LOBBY) return false;
        PlayerData d = players.remove(p.getUniqueId());
        if (d == null) return false;
        p.sendMessage(Component.text("Вы вышли из команды.").color(NamedTextColor.YELLOW));
        return true;
    }

    private void beginPlaying() {

        players.values().removeIf(d -> d.team() == 0);

        if (players.size() < plugin.cfg().minPlayers()) {
            Bukkit.broadcast(Component.text("§c[ГИ] Недостаточно игроков (нужно минимум " + plugin.cfg().minPlayers() + "). Игра отменена."));
            forceStop();
            return;
        }

        soloMode = (players.size() == 1);

        Set<Integer> teams = new HashSet<>();
        for (PlayerData d : players.values()) teams.add(d.team());
        if (!soloMode && teams.size() < 2) {
            Bukkit.broadcast(Component.text("§c[ГИ] Все игроки в одной команде — нужно минимум 2 команды. Отмена."));
            forceStop();
            return;
        }

        World w = plugin.cfg().world();
        w.setGameRule(GameRule.NATURAL_REGENERATION, true);
        w.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);

        w.setGameRule(GameRule.KEEP_INVENTORY, false);

        w.setDifficulty(org.bukkit.Difficulty.HARD);
        w.setPVP(true);

        int filled = loot.fillAll();
        plugin.getLogger().info("Наполнено сундуков: " + filled);

        border.start();

        lifts.start();

        killzones.start();

        playTheme();

        java.util.List<Player> alivePlayers = new java.util.ArrayList<>();
        for (PlayerData d : players.values()) {
            Player p = Bukkit.getPlayer(d.uuid());
            if (p == null) continue;
            Location sp = plugin.cfg().spawn(d.team());
            if (sp == null) sp = plugin.cfg().center();
            if (sp == null) sp = plugin.cfg().lobby();
            if (sp != null) p.teleport(sp);
            preparePlayingPlayer(p);
            p.showTitle(Title.title(
                    Component.text(TeamColors.name(d.team())).color(TeamColors.color(d.team()))
                            .decoration(TextDecoration.BOLD, true),
                    Component.text("Старт через " + plugin.cfg().cageTime() + " сек").color(NamedTextColor.YELLOW),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(2), Duration.ofMillis(500))
            ));
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1.5f);
            alivePlayers.add(p);
        }

        cages.buildForAll(alivePlayers);
        cagesActive = true;

        state = GameState.PLAYING;
        playingSeconds = 0;
        playingSubTicks = 0;
        pvpEnabled = false;
        overtime = false;
        overtimeDamageCounter = 0;
        ticksLeft = Integer.MAX_VALUE;

        Bukkit.broadcast(Component.text("§6[ГИ] §a§lИгра началась! §7Удачи!"));
    }

    private void prepLobby(Player p) {
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        p.setGameMode(GameMode.ADVENTURE);
        p.setHealth(20.0);
        p.setFoodLevel(20);
        p.setSaturation(20f);
        p.setFireTicks(0);
        p.setFallDistance(0f);
        p.setAllowFlight(false);
        p.setFlying(false);
        p.getInventory().clear();
    }

    private void preparePlayingPlayer(Player p) {
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        var maxHp = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        if (maxHp != null) maxHp.setBaseValue(maxHp.getDefaultValue());
        var atk = p.getAttribute(org.bukkit.attribute.Attribute.ATTACK_DAMAGE);
        if (atk != null) atk.setBaseValue(atk.getDefaultValue());
        p.setHealth(20.0);
        p.setFoodLevel(20);
        p.setSaturation(20f);
        p.setFireTicks(0);
        p.setFallDistance(0f);
        p.setAllowFlight(false);
        p.setFlying(false);
        p.setGameMode(GameMode.SURVIVAL);
        p.getInventory().clear();
    }

    private void startTicker() {
        if (task != null) task.cancel();
        task = new BukkitRunnable() {
            @Override
            public void run() {
                try { tick(); } catch (Throwable t) {
                    plugin.getLogger().severe("Ошибка в тике: " + t);
                    t.printStackTrace();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void tick() {
        if (state == GameState.IDLE) return;

        if (state == GameState.LOBBY) {
            ticksLeft--;
            int sec = (ticksLeft + 19) / 20;
            if (ticksLeft % 20 == 0 && sec > 0 && sec <= 5) {
                Bukkit.broadcast(Component.text("§6[ГИ] §eСтарт через §c" + sec + " §eсек..."));
            }
            if (ticksLeft <= 0) beginPlaying();
            return;
        }

        if (state == GameState.PLAYING) {

            playingSubTicks++;
            if (playingSubTicks >= 20) {
                playingSubTicks = 0;
                playingSeconds++;
                onSecondElapsed(playingSeconds);
            }

            if (overtime) {
                overtimeDamageCounter++;
                if (overtimeDamageCounter >= plugin.cfg().overtimeDamageIntervalTicks()) {
                    overtimeDamageCounter = 0;
                    applyOvertimeDamage();
                }
            }

            if (playingSubTicks % 5 == 0) updateActionBars();

            checkWin();
            return;
        }

        if (state == GameState.ENDING) {
            ticksLeft--;
            if (ticksLeft <= 0) forceStop();
        }
    }

    private void onSecondElapsed(int sec) {
        int cageTime = plugin.cfg().cageTime();

        int gameSec = sec - cageTime;

        if (cagesActive && sec >= cageTime) {
            cages.clear();
            cagesActive = false;
            for (PlayerData d : players.values()) {
                if (!d.alive()) continue;
                Player p = Bukkit.getPlayer(d.uuid());
                if (p == null) continue;
                p.showTitle(Title.title(
                        Component.text("ВПЕРЁД!").color(NamedTextColor.GREEN).decoration(TextDecoration.BOLD, true),
                        Component.text("Барьеры сняты").color(NamedTextColor.GRAY),
                        Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(1), Duration.ofMillis(300))
                ));
                p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1.5f);
            }
            Bukkit.broadcast(Component.text("§6[ГИ] §aБарьеры сняты! §7PvP включится через "
                    + plugin.cfg().pvpTime() + " сек."));
        }

        if (gameSec < 0) return;

        if (!pvpEnabled && gameSec >= plugin.cfg().pvpTime()) {
            pvpEnabled = true;
            for (PlayerData d : players.values()) {
                if (!d.alive()) continue;
                Player p = Bukkit.getPlayer(d.uuid());
                if (p == null) continue;
                p.showTitle(Title.title(
                        Component.text("PVP!").color(NamedTextColor.RED).decoration(TextDecoration.BOLD, true),
                        Component.text("Сражайтесь!").color(NamedTextColor.GRAY),
                        Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(2), Duration.ofMillis(400))
                ));
                p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.7f, 1.5f);
            }
            Bukkit.broadcast(Component.text("§6[ГИ] §c§l⚔ PVP ВКЛЮЧЁН! ⚔"));
        }

        int triggeredStage = border.tickSeconds(gameSec);
        if (triggeredStage >= 0) {
            net.cubo.hg.config.HgConfig.BorderStage st = plugin.cfg().borderStages().get(triggeredStage);
            int total = plugin.cfg().borderStages().size();
            int overtimeAt = plugin.cfg().overtimeAt();
            int leftToOver = Math.max(0, overtimeAt - gameSec);
            Bukkit.broadcast(Component.text("§6[ГИ] §eБордер сжимается §7(стадия " + (triggeredStage + 1)
                    + "/" + total + ")§e: §c" + st.size() + " §eза §c" + st.duration() + "§eс §7| §cОвертайм через §6"
                    + leftToOver + "с"));
            for (PlayerData d : players.values()) {
                if (!d.alive()) continue;
                Player p = Bukkit.getPlayer(d.uuid());
                if (p != null) p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.5f, 1f);
            }
        }

        int overtimeAt = plugin.cfg().overtimeAt();
        if (!overtime && gameSec >= overtimeAt) {
            overtime = true;
            overtimeDamageCounter = 0;
            for (PlayerData d : players.values()) {
                if (!d.alive()) continue;
                Player p = Bukkit.getPlayer(d.uuid());
                if (p == null) continue;

                p.showTitle(Title.title(
                        Component.text("ОВЕРТАЙМ").color(NamedTextColor.DARK_RED).decoration(TextDecoration.BOLD, true),
                        Component.text("Все получают урон каждые "
                                        + (plugin.cfg().overtimeDamageIntervalTicks() / 20.0) + "с")
                                .color(NamedTextColor.RED),
                        Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(500))
                ));
                p.playSound(p.getLocation(), Sound.ENTITY_WITHER_DEATH, 1f, 0.7f);
            }
            Bukkit.broadcast(Component.text("§4§l[ОВЕРТАЙМ] §rВсе получают урон каждые "
                    + (plugin.cfg().overtimeDamageIntervalTicks() / 20.0) + "с!"));
        }
    }

    private void applyOvertimeDamage() {
        double dmg = plugin.cfg().overtimeDamageAmount();
        for (PlayerData d : players.values()) {
            if (!d.alive()) continue;
            Player p = Bukkit.getPlayer(d.uuid());
            if (p == null) continue;

            p.damage(dmg);
        }
    }

    private void updateActionBars() {
        int sec = playingSeconds;
        int cageTime = plugin.cfg().cageTime();
        int gameSec = sec - cageTime;
        Component msg;
        java.util.List<net.cubo.hg.config.HgConfig.BorderStage> stages = plugin.cfg().borderStages();
        int nextStageIdx = -1;
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i).at() > gameSec) { nextStageIdx = i; break; }
        }
        int overtimeAt = plugin.cfg().overtimeAt();

        if (cagesActive) {
            int left = Math.max(0, cageTime - sec);
            msg = Component.text("§e⏳ Старт через §6" + left + "с");
        } else if (!pvpEnabled) {
            int left = Math.max(0, plugin.cfg().pvpTime() - gameSec);
            msg = Component.text("§7Грейс §8| §ePVP через §6" + left + "с");
        } else if (overtime) {
            msg = Component.text("§4§lОВЕРТАЙМ §rвсе теряют HP");
        } else if (nextStageIdx >= 0) {
            int left = Math.max(0, stages.get(nextStageIdx).at() - gameSec);
            int total = stages.size();
            int currentDone = nextStageIdx;
            msg = Component.text("§cБордер §7(" + currentDone + "/" + total + ") §8| §eСлед. стадия через §6" + left + "с");
        } else {
            int left = Math.max(0, overtimeAt - gameSec);
            msg = Component.text("§cБордер сжимается §7| §eОВЕРТАЙМ через §6" + left + "с");
        }
        for (PlayerData d : players.values()) {
            Player p = Bukkit.getPlayer(d.uuid());
            if (p == null) continue;
            p.sendActionBar(msg);
        }
    }

    private void checkWin() {
        Set<Integer> alive = new HashSet<>();
        for (PlayerData d : players.values()) {
            if (d.alive()) alive.add(d.team());
        }
        if (soloMode) {

            if (alive.isEmpty()) endDraw();
            return;
        }
        if (alive.size() == 1) {
            int winner = alive.iterator().next();
            endWith(winner);
        } else if (alive.isEmpty()) {
            endDraw();
        }
    }

    public void onDeath(Player victim, Player killer) {
        PlayerData v = data(victim);
        if (v == null || !v.alive()) return;
        v.setAlive(false);

        victim.setGameMode(GameMode.SPECTATOR);

        Component msg = Component.text("§7☠ ").append(victim.name())
                .append(Component.text(" §7выбыл!").color(NamedTextColor.GRAY));
        if (killer != null) {
            PlayerData k = data(killer);
            if (k != null) k.addKill();
            msg = Component.text("§7☠ ").append(victim.name())
                    .append(Component.text(" §7убит §c").color(NamedTextColor.GRAY))
                    .append(killer.name());
        }
        Bukkit.broadcast(msg);

        int teamAlive = 0;
        for (PlayerData d : players.values()) {
            if (d.alive() && d.team() == v.team()) teamAlive++;
        }
        if (teamAlive == 0) {
            Bukkit.broadcast(Component.text("§6[ГИ] Команда ")
                    .append(Component.text(TeamColors.name(v.team())).color(TeamColors.color(v.team())))
                    .append(Component.text(" §6полностью выбита!")));
        }
    }

    private void endWith(int team) {
        if (state == GameState.ENDING) return;
        state = GameState.ENDING;
        ticksLeft = plugin.cfg().endingTime() * 20;

        World w = plugin.cfg().world();
        w.setDifficulty(org.bukkit.Difficulty.PEACEFUL);
        w.setGameRule(GameRule.KEEP_INVENTORY, true);

        Title t = Title.title(
                Component.text(TeamColors.name(team)).color(TeamColors.color(team))
                        .decoration(TextDecoration.BOLD, true),
                Component.text("ПОБЕДА!").color(NamedTextColor.GOLD),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(4), Duration.ofSeconds(1))
        );
        for (PlayerData d : players.values()) {
            Player p = Bukkit.getPlayer(d.uuid());
            if (p == null) continue;
            p.showTitle(t);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);

            grantEndingFlight(p);
        }
        Bukkit.broadcast(Component.text("§6§l[ГИ] ПОБЕДА: ")
                .append(Component.text(TeamColors.name(team)).color(TeamColors.color(team))));
    }

    private void endDraw() {
        if (state == GameState.ENDING) return;
        state = GameState.ENDING;
        ticksLeft = plugin.cfg().endingTime() * 20;
        World w = plugin.cfg().world();
        w.setDifficulty(org.bukkit.Difficulty.PEACEFUL);
        w.setGameRule(GameRule.KEEP_INVENTORY, true);
        for (PlayerData d : players.values()) {
            Player p = Bukkit.getPlayer(d.uuid());
            if (p == null) continue;
            p.showTitle(Title.title(
                    Component.text("НИЧЬЯ").color(NamedTextColor.YELLOW),
                    Component.empty(),
                    Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofSeconds(1))
            ));
            grantEndingFlight(p);
        }
        Bukkit.broadcast(Component.text("§6[ГИ] §eНичья!"));
    }

    private void grantEndingFlight(Player p) {
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        p.addPotionEffect(new PotionEffect(org.bukkit.potion.PotionEffectType.RESISTANCE,
                plugin.cfg().endingTime() * 20 + 40, 4, true, false));
        p.setFireTicks(0);
        p.setFallDistance(0f);
        p.setAllowFlight(true);
        p.setFlying(true);
    }

    public void forceStop() {
        if (state == GameState.IDLE) return;
        if (task != null) { task.cancel(); task = null; }

        for (PlayerData d : players.values()) {
            Player p = Bukkit.getPlayer(d.uuid());
            if (p == null) continue;
            for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
            p.setGameMode(GameMode.ADVENTURE);
            p.setAllowFlight(false);
            p.setFlying(false);
            p.getInventory().clear();
            Location lobby = plugin.cfg().lobby();
            if (lobby != null) p.teleport(lobby);
        }

        loot.clearAll();
        loot.removePlaced();

        loot.removeGroundDrops();
        border.reset();
        cages.clear();
        lifts.stop();
        killzones.stop();
        stopTheme();

        World w = plugin.cfg().world();
        w.setGameRule(GameRule.NATURAL_REGENERATION, false);
        w.setGameRule(GameRule.KEEP_INVENTORY, true);
        w.setDifficulty(org.bukkit.Difficulty.PEACEFUL);

        players.clear();
        playingSeconds = 0;
        playingSubTicks = 0;
        cagesActive = false;
        pvpEnabled = false;
        overtime = false;
        overtimeDamageCounter = 0;
        soloMode = false;
        state = GameState.IDLE;

        Bukkit.broadcast(Component.text("§7[ГИ] Игра завершена."));
    }

    public void removePlayer(UUID uuid) {
        PlayerData d = players.remove(uuid);
        if (d != null && state == GameState.PLAYING) checkWin();
    }

    private void playTheme() {
        stopTheme();
        String pick = plugin.cfg().theme();
        if (pick == null || pick.isBlank()) return;
        currentTheme = pick;
        float vol = plugin.cfg().themeVolume();
        plugin.getLogger().info("Запускаю тему '" + pick + "' в канал RECORDS, volume=" + vol);
        for (PlayerData d : players.values()) {
            Player p = Bukkit.getPlayer(d.uuid());
            if (p == null) continue;
            try {
                p.playSound(p.getLocation(), pick, org.bukkit.SoundCategory.RECORDS, vol, 1f);
            } catch (Throwable t) {
                plugin.getLogger().warning("Не удалось проиграть '" + pick + "': " + t.getMessage());
            }
        }
    }

    private void stopTheme() {
        if (currentTheme == null) return;
        String key = currentTheme;
        currentTheme = null;
        for (PlayerData d : players.values()) {
            Player p = Bukkit.getPlayer(d.uuid());
            if (p == null) continue;
            try {
                p.stopSound(key, org.bukkit.SoundCategory.RECORDS);
            } catch (Throwable ignored) {}
        }
    }
}
