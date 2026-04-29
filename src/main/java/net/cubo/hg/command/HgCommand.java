package net.cubo.hg.command;

import net.cubo.hg.HgPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HgCommand implements CommandExecutor, TabCompleter {

    private final HgPlugin plugin;

    public HgCommand(HgPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length == 0) { help(s); return true; }

        switch (args[0].toLowerCase()) {
            case "help" -> help(s);
            case "start" -> {
                if (!s.hasPermission("hg.admin")) { s.sendMessage("§cНет прав."); return true; }
                plugin.game().startLobby(s);
            }
            case "stop" -> {
                if (!s.hasPermission("hg.admin")) { s.sendMessage("§cНет прав."); return true; }
                plugin.game().forceStop();
            }
            case "reload" -> {
                if (!s.hasPermission("hg.admin")) { s.sendMessage("§cНет прав."); return true; }
                plugin.cfg().reload();
                s.sendMessage(Component.text("Конфиг перезагружен.").color(NamedTextColor.GREEN));
            }
            case "join" -> join(s, args);
            case "leave" -> leave(s);
            case "setlobby" -> {
                if (!check(s)) return true;
                plugin.cfg().setLobby(((Player) s).getLocation());
                s.sendMessage("§aЛобби установлено.");
            }
            case "setcenter" -> {
                if (!check(s)) return true;
                plugin.cfg().setCenter(((Player) s).getLocation());
                s.sendMessage("§aЦентр (для бордера) установлен.");
            }
            case "setspawn" -> setspawn(s, args);
            case "addchest" -> addchest(s, args);
            case "clearchests" -> clearchests(s, args);
            case "addlift" -> addlift(s, args);
            case "clearlifts" -> {
                if (!s.hasPermission("hg.admin")) { s.sendMessage("§cНет прав."); return true; }
                plugin.cfg().clearLifts();
                s.sendMessage("§aВсе зоны левитации удалены.");
            }
            case "addkillzone" -> addkillzone(s, args);
            case "clearkillzones" -> {
                if (!s.hasPermission("hg.admin")) { s.sendMessage("§cНет прав."); return true; }
                plugin.cfg().clearKillzones();
                s.sendMessage("§aВсе смертельные зоны удалены.");
            }
            case "additem" -> additem(s, args);
            case "clearloot" -> {
                if (!s.hasPermission("hg.admin")) { s.sendMessage("§cНет прав."); return true; }
                plugin.cfg().clearLoot();
                s.sendMessage("§aЛут-пул очищен.");
            }
            case "show" -> show(s);
            default -> help(s);
        }
        return true;
    }

    private boolean check(CommandSender s) {
        if (!(s instanceof Player)) { s.sendMessage("§cТолько от лица игрока."); return false; }
        if (!s.hasPermission("hg.admin")) { s.sendMessage("§cНет прав."); return false; }
        return true;
    }

    private void join(CommandSender s, String[] args) {
        if (!(s instanceof Player p)) { s.sendMessage("§cТолько от лица игрока."); return; }
        if (args.length < 2) {
            p.sendMessage("§cУкажи цвет команды: §f/hg join <red|orange|yellow|green|aqua|blue|purple|pink>");
            return;
        }
        int t = net.cubo.hg.game.TeamColors.parse(args[1]);
        if (t == 0) {
            p.sendMessage("§cНеизвестная команда: §f" + args[1]);
            p.sendMessage("§7Доступно: red, orange, yellow, green, aqua, blue, purple, pink");
            return;
        }
        if (t > plugin.cfg().teamCount()) {
            p.sendMessage("§cСейчас доступно только §f" + plugin.cfg().teamCount() + " §cкоманд.");
            return;
        }
        plugin.game().joinTeam(p, t);
    }

    private void leave(CommandSender s) {
        if (!(s instanceof Player p)) { s.sendMessage("§cТолько от лица игрока."); return; }
        plugin.game().leaveTeam(p);
    }

    private void setspawn(CommandSender s, String[] args) {
        if (!check(s)) return;
        if (args.length < 2) { s.sendMessage("§c/hg setspawn <1-8>"); return; }
        int t;
        try { t = Integer.parseInt(args[1]); }
        catch (NumberFormatException e) { s.sendMessage("§cНомер должен быть числом."); return; }
        if (t < 1 || t > 8) { s.sendMessage("§cОт 1 до 8."); return; }
        plugin.cfg().setSpawn(t, ((Player) s).getLocation());
        s.sendMessage("§aСпавн команды " + t + " установлен.");
    }

    private void addchest(CommandSender s, String[] args) {
        if (!check(s)) return;
        if (args.length < 2 || (!args[1].equalsIgnoreCase("center") && !args[1].equalsIgnoreCase("spread"))) {
            s.sendMessage("§c/hg addchest <center|spread>");
            s.sendMessage("§7  center — сундук всегда ставится при старте раунда");
            s.sendMessage("§7  spread — войдёт в случайную выборку (доля задаётся chests-spread-fraction в конфиге)");
            return;
        }
        Player p = (Player) s;
        org.bukkit.block.Block target = p.getTargetBlockExact(6);
        if (target == null || !isLootable(target.getType())) {
            target = p.getLocation().getBlock();
            if (!isLootable(target.getType())) {
                s.sendMessage("§cСмотри на сундук/бочку или встань на сундук. Текущий тип: " + target.getType());
                return;
            }
        }
        plugin.cfg().addChest(args[1].toLowerCase(), target);
        s.sendMessage("§aДобавлен §f" + target.getType() + " §aв §7" + args[1] + " §a("
                + target.getX() + ", " + target.getY() + ", " + target.getZ() + ")");
    }

    private boolean isLootable(org.bukkit.Material m) {
        return m == org.bukkit.Material.CHEST
                || m == org.bukkit.Material.TRAPPED_CHEST
                || m == org.bukkit.Material.BARREL;
    }

    private final java.util.Map<java.util.UUID, int[]> liftPos1 = new java.util.HashMap<>();

    private void addlift(CommandSender s, String[] args) {
        if (!check(s)) return;
        Player p = (Player) s;
        if (args.length < 2) {
            s.sendMessage("§e=== Зоны левитации ===");
            s.sendMessage("§7Сценарий: §a1) §7встань в одну точку трубы и пиши §f/hg addlift pos1");
            s.sendMessage("§a2) §7встань во вторую (диагональ) и пиши §f/hg addlift pos2 <level>");
            s.sendMessage("§7  level — сила подъёма (1-9). Уровень 1 ≈ 0.9 блока/сек, 5 ≈ 4.5 блока/сек.");
            return;
        }
        String sub = args[1].toLowerCase();
        org.bukkit.Location loc = p.getLocation();
        int x = loc.getBlockX(), y = loc.getBlockY(), z = loc.getBlockZ();
        if (sub.equals("pos1")) {
            liftPos1.put(p.getUniqueId(), new int[]{x, y, z});
            s.sendMessage("§aТочка 1: §f" + x + ", " + y + ", " + z + "§7. Теперь встань во вторую точку и /hg addlift pos2 <level>");
        } else if (sub.equals("pos2")) {
            int[] p1 = liftPos1.get(p.getUniqueId());
            if (p1 == null) { s.sendMessage("§cСначала /hg addlift pos1"); return; }
            int level = 3;
            if (args.length >= 3) {
                try { level = Integer.parseInt(args[2]); }
                catch (NumberFormatException e) { s.sendMessage("§cЦелый уровень 1-9"); return; }
            }
            if (level < 1 || level > 9) { s.sendMessage("§cУровень должен быть 1-9"); return; }
            plugin.cfg().addLift(p1[0], p1[1], p1[2], x, y, z, level);
            liftPos1.remove(p.getUniqueId());
            s.sendMessage("§aДобавлена зона левитации §7(" + p1[0] + "," + p1[1] + "," + p1[2]
                    + " ↔ " + x + "," + y + "," + z + ") §aуровень §6" + level);
        } else {
            s.sendMessage("§c/hg addlift pos1 §7или §c/hg addlift pos2 <level>");
        }
    }

    private final java.util.Map<java.util.UUID, int[]> killzonePos1 = new java.util.HashMap<>();

    private void addkillzone(CommandSender s, String[] args) {
        if (!check(s)) return;
        Player p = (Player) s;
        if (args.length < 2) {
            s.sendMessage("§e=== Смертельные зоны ===");
            s.sendMessage("§7Сценарий: §a1) §7встань в одну точку и пиши §f/hg addkillzone pos1");
            s.sendMessage("§a2) §7встань во вторую (диагональ) и пиши §f/hg addkillzone pos2");
            s.sendMessage("§7Любой игрок, попавший в зону, мгновенно умирает.");
            return;
        }
        String sub = args[1].toLowerCase();
        org.bukkit.Location loc = p.getLocation();
        int x = loc.getBlockX(), y = loc.getBlockY(), z = loc.getBlockZ();
        if (sub.equals("pos1")) {
            killzonePos1.put(p.getUniqueId(), new int[]{x, y, z});
            s.sendMessage("§aТочка 1: §f" + x + ", " + y + ", " + z + "§7. Теперь /hg addkillzone pos2");
        } else if (sub.equals("pos2")) {
            int[] p1 = killzonePos1.get(p.getUniqueId());
            if (p1 == null) { s.sendMessage("§cСначала /hg addkillzone pos1"); return; }
            plugin.cfg().addKillzone(p1[0], p1[1], p1[2], x, y, z);
            killzonePos1.remove(p.getUniqueId());
            s.sendMessage("§aДобавлена смертельная зона §7(" + p1[0] + "," + p1[1] + "," + p1[2]
                    + " ↔ " + x + "," + y + "," + z + ")");
        } else {
            s.sendMessage("§c/hg addkillzone pos1 §7или §c/hg addkillzone pos2");
        }
    }

    private void clearchests(CommandSender s, String[] args) {
        if (!s.hasPermission("hg.admin")) { s.sendMessage("§cНет прав."); return; }
        if (args.length >= 2) {
            String list = args[1].toLowerCase();
            if (!list.equals("center") && !list.equals("spread")) {
                s.sendMessage("§c/hg clearchests [center|spread]");
                return;
            }
            plugin.cfg().clearChests(list);
            s.sendMessage("§aСписок §f" + list + " §aочищен.");
        } else {
            plugin.cfg().clearChests();
            s.sendMessage("§aОба списка сундуков очищены.");
        }
    }

    private void additem(CommandSender s, String[] args) {
        if (!s.hasPermission("hg.admin")) { s.sendMessage("§cНет прав."); return; }
        if (args.length < 5) {
            s.sendMessage("§c/hg additem <material> <weight> <min> <max> [damage]");
            s.sendMessage("§7Например: /hg additem shield 6 1 1 316  §8(щит с прочностью ~20)");
            return;
        }
        Material m = Material.matchMaterial(args[1]);
        if (m == null) { s.sendMessage("§cНеизвестный материал: " + args[1]); return; }
        int w, mn, mx, dmg = 0;
        try {
            w = Integer.parseInt(args[2]);
            mn = Integer.parseInt(args[3]);
            mx = Integer.parseInt(args[4]);
            if (args.length >= 6) dmg = Integer.parseInt(args[5]);
        } catch (NumberFormatException e) {
            s.sendMessage("§cЦелые числа после материала.");
            return;
        }
        plugin.cfg().addLootItem(m, w, mn, mx, dmg);
        s.sendMessage("§aДобавлено: " + m.name() + " (вес=" + w + ", " + mn + "-" + mx
                + (dmg > 0 ? ", damage=" + dmg : "") + ")");
    }

    private void show(CommandSender s) {
        s.sendMessage("§6=== HG ===");
        s.sendMessage("§eСостояние: §f" + plugin.game().state());
        s.sendMessage("§eКоманд: §f" + plugin.cfg().teamCount());
        s.sendMessage("§eМин. игроков: §f" + plugin.cfg().minPlayers());
        s.sendMessage("§eТайминги: lobby=" + plugin.cfg().lobbyTime()
                + " cage=" + plugin.cfg().cageTime()
                + " pvp=" + plugin.cfg().pvpTime()
                + " end=" + plugin.cfg().endingTime());
        s.sendMessage("§eБордер старт: " + plugin.cfg().borderStartSize() + ", стадий: " + plugin.cfg().borderStages().size()
                + ", овертайм на " + plugin.cfg().overtimeAt() + "с");
        for (int i = 0; i < plugin.cfg().borderStages().size(); i++) {
            net.cubo.hg.config.HgConfig.BorderStage st = plugin.cfg().borderStages().get(i);
            s.sendMessage("§7  стадия " + (i+1) + ": at=" + st.at() + "с → размер=" + st.size() + " за " + st.duration() + "с");
        }
        s.sendMessage("§eОвертайм: " + plugin.cfg().overtimeDamageAmount() + " HP каждые "
                + (plugin.cfg().overtimeDamageIntervalTicks() / 20.0) + "с");
        s.sendMessage("§eСундуков: center=" + plugin.cfg().chestsCenter().size()
                + ", spread=" + plugin.cfg().chestsSpread().size()
                + " (берётся " + (int)(plugin.cfg().chestsSpreadFraction() * 100) + "%)");
        s.sendMessage("§eЛут-пул: " + plugin.cfg().loot().size() + " предм.");
        for (int i = 1; i <= 8; i++) {
            var l = plugin.cfg().spawn(i);
            if (l == null) continue;
            s.sendMessage("§7Спавн " + i + ": " + (int)l.getX() + "," + (int)l.getY() + "," + (int)l.getZ());
        }
    }

    private void help(CommandSender s) {
        s.sendMessage("§6=== HUNGER GAMES ===");
        s.sendMessage("§e/hg join <red|orange|yellow|green|aqua|blue|purple|pink> §7- вступить в команду");
        s.sendMessage("§e/hg leave §7- выйти из команды");
        if (s.hasPermission("hg.admin")) {
            s.sendMessage("§c--- Админ ---");
            s.sendMessage("§e/hg start §7- запустить лобби");
            s.sendMessage("§e/hg stop §7- остановить");
            s.sendMessage("§e/hg reload §7- перезагрузить конфиг");
            s.sendMessage("§e/hg show §7- показать конфиг");
            s.sendMessage("§e/hg setlobby §7- лобби по позиции");
            s.sendMessage("§e/hg setcenter §7- центр бордера");
            s.sendMessage("§e/hg setspawn <1-8>");
            s.sendMessage("§e/hg addchest <center|spread> §7- добавить сундук в список");
            s.sendMessage("§e/hg clearchests [center|spread] §7- очистить (без аргумента — оба)");
            s.sendMessage("§e/hg addlift pos1 §7- встань в первый угол трубы");
            s.sendMessage("§e/hg addlift pos2 <level> §7- встань во второй угол, level=1-9");
            s.sendMessage("§e/hg clearlifts §7- удалить все зоны левитации");
            s.sendMessage("§e/hg addkillzone pos1/pos2 §7- смертельная зона (вход = смерть)");
            s.sendMessage("§e/hg clearkillzones §7- удалить все смертельные зоны");
            s.sendMessage("§e/hg additem <mat> <weight> <min> <max>");
            s.sendMessage("§e/hg clearloot §7- очистить лут-пул");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length == 1) {
            List<String> base = new ArrayList<>(Arrays.asList("join", "leave", "help", "show"));
            if (s.hasPermission("hg.admin")) {
                base.addAll(Arrays.asList("start", "stop", "reload", "setlobby", "setcenter",
                        "setspawn", "addchest", "clearchests", "addlift", "clearlifts",
                        "addkillzone", "clearkillzones",
                        "additem", "clearloot"));
            }
            return filter(base, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("join")) {
            return filter(Arrays.asList(net.cubo.hg.game.TeamColors.allKeys()), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("setspawn")) {
            List<String> nums = new ArrayList<>();
            for (int i = 1; i <= 8; i++) nums.add(String.valueOf(i));
            return filter(nums, args[1]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("addchest") || args[0].equalsIgnoreCase("clearchests"))) {
            return filter(Arrays.asList("center", "spread"), args[1]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("addlift") || args[0].equalsIgnoreCase("addkillzone"))) {
            return filter(Arrays.asList("pos1", "pos2"), args[1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> all, String prefix) {
        List<String> out = new ArrayList<>();
        String low = prefix.toLowerCase();
        for (String a : all) if (a.toLowerCase().startsWith(low)) out.add(a);
        return out;
    }
}
