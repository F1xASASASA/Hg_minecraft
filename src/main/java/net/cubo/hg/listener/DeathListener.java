package net.cubo.hg.listener;

import net.cubo.hg.HgPlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

public class DeathListener implements Listener {

    private final HgPlugin plugin;

    public DeathListener(HgPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getPlayer();
        if (!plugin.game().isParticipant(victim)) return;
        if (!plugin.game().isPlaying()) return;
        Player killer = victim.getKiller();
        plugin.game().onDeath(victim, killer);

        e.deathMessage(null);
    }
}
