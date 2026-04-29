package net.cubo.hg.arena;

import net.cubo.hg.HgPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

public class LiftManager {

    private final HgPlugin plugin;
    private BukkitTask task;

    public LiftManager(HgPlugin plugin) { this.plugin = plugin; }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 5L, 5L);
    }

    public void stop() {
        if (task != null) { task.cancel(); task = null; }
    }

    private void tick() {
        var lifts = plugin.cfg().lifts();
        if (lifts == null || lifts.isEmpty()) return;
        for (Player p : plugin.cfg().world().getPlayers()) {
            if (!plugin.game().isParticipant(p)) continue;
            if (!plugin.game().isPlaying()) continue;

            for (var l : lifts) {
                if (l.contains(p.getLocation())) {
                    int level = Math.max(0, l.level() - 1);

                    p.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 10, level, true, false, false));
                    break;
                }
            }
        }
    }
}
