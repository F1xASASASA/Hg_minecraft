package net.cubo.hg.listener;

import net.cubo.hg.HgPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class JoinQuitListener implements Listener {

    private final HgPlugin plugin;

    public JoinQuitListener(HgPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        if (!plugin.game().isParticipant(e.getPlayer())) return;

        if (plugin.game().isPlaying()) {
            var d = plugin.game().data(e.getPlayer());
            if (d != null && d.alive()) {
                d.setAlive(false);
            }
        }
        plugin.game().removePlayer(e.getPlayer().getUniqueId());
    }
}
