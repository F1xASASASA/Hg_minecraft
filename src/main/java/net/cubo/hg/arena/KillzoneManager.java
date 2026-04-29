package net.cubo.hg.arena;

import net.cubo.hg.HgPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

public class KillzoneManager {

    private final HgPlugin plugin;
    private BukkitTask task;

    public KillzoneManager(HgPlugin plugin) { this.plugin = plugin; }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 5L, 5L);
    }

    public void stop() {
        if (task != null) { task.cancel(); task = null; }
    }

    private void tick() {
        if (!plugin.game().isPlaying()) return;
        var zones = plugin.cfg().killzones();
        if (zones == null || zones.isEmpty()) return;
        for (Player p : plugin.cfg().world().getPlayers()) {
            if (!plugin.game().isParticipant(p)) continue;
            var d = plugin.game().data(p);
            if (d == null || !d.alive()) continue;
            if (p.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
            for (var z : zones) {
                if (z.contains(p.getLocation())) {

                    p.setHealth(0.0);
                    break;
                }
            }
        }
    }
}
