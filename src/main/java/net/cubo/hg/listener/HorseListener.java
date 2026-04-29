package net.cubo.hg.listener;

import net.cubo.hg.HgPlugin;
import org.bukkit.entity.Horse;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;

public class HorseListener implements Listener {

    private final HgPlugin plugin;

    public HorseListener(HgPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        if (!plugin.game().isPlaying()) return;
        if (e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.SPAWNER_EGG) return;
        if (!(e.getEntity() instanceof Horse horse)) return;

        Player nearest = null;
        double bestDist = 6 * 6;
        for (Player p : horse.getWorld().getPlayers()) {
            if (!plugin.game().isParticipant(p)) continue;
            double d = p.getLocation().distanceSquared(horse.getLocation());
            if (d < bestDist) {
                bestDist = d;
                nearest = p;
            }
        }
        if (nearest != null) horse.setOwner(nearest);
        horse.setTamed(true);
        horse.setAdult();

    }
}
