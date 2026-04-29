package net.cubo.hg.listener;

import net.cubo.hg.HgPlugin;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

public class DamageListener implements Listener {

    private final HgPlugin plugin;

    public DamageListener(HgPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;

        Player attacker = null;
        if (e.getDamager() instanceof Player p) attacker = p;
        else if (e.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) attacker = p;
        if (attacker == null) return;

        if (!plugin.game().isParticipant(attacker) && !plugin.game().isParticipant(victim)) return;

        if (plugin.game().isLobby() || plugin.game().isGrace()) {
            e.setCancelled(true);
            return;
        }

        var a = plugin.game().data(attacker);
        var v = plugin.game().data(victim);
        if (a != null && v != null && a.team() != 0 && a.team() == v.team()) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e instanceof EntityDamageByEntityEvent) return;
        if (!(e.getEntity() instanceof Player p)) return;
        if (!plugin.game().isParticipant(p)) return;
        if (plugin.game().isLobby() || plugin.game().isGrace()) {
            e.setCancelled(true);
        }
    }
}
