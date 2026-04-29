package net.cubo.hg.arena;

import net.cubo.hg.HgPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Map;

public class CageManager {

    private final HgPlugin plugin;
    private final Map<Location, BlockData> placed = new LinkedHashMap<>();

    public CageManager(HgPlugin plugin) { this.plugin = plugin; }

    public void buildForAll(Iterable<? extends Player> players) {
        clear();
        for (Player p : players) buildAt(p.getLocation());
    }

    private void buildAt(Location center) {
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    boolean isInside = (dy >= 0 && dy <= 1) && (dx == 0 && dz == 0);
                    if (isInside) continue;
                    Block b = center.getWorld().getBlockAt(cx + dx, cy + dy, cz + dz);
                    if (!b.getType().isAir()) continue;
                    placed.put(b.getLocation(), b.getBlockData().clone());
                    b.setType(Material.BARRIER, false);
                }
            }
        }
    }

    public void clear() {
        for (Map.Entry<Location, BlockData> e : placed.entrySet()) {
            Block b = e.getKey().getBlock();
            if (b.getType() == Material.BARRIER) {
                b.setBlockData(e.getValue(), false);
            }
        }
        placed.clear();
    }

    public boolean isActive() { return !placed.isEmpty(); }
}
