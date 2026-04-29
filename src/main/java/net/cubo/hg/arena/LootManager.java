package net.cubo.hg.arena;

import net.cubo.hg.HgPlugin;
import net.cubo.hg.config.HgConfig;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class LootManager {

    private final HgPlugin plugin;
    private final Random rng = new Random();

    private final List<Location> placedThisRound = new ArrayList<>();

    public LootManager(HgPlugin plugin) { this.plugin = plugin; }

    public int fillAll() {

        removePlaced();

        World w = plugin.cfg().world();
        if (w == null) return 0;

        int placed = 0;

        Set<Location> placedSet = new HashSet<>();

        for (HgConfig.ChestPos pos : plugin.cfg().chestsCenter()) {
            Location key = pos.toLocation(w);
            if (placedSet.contains(key)) continue;
            placedSet.add(key);
            if (placeChest(pos, w)) placed++;
        }

        List<HgConfig.ChestPos> spread = new ArrayList<>(plugin.cfg().chestsSpread());
        Collections.shuffle(spread, rng);
        int take = (int) Math.round(spread.size() * plugin.cfg().chestsSpreadFraction());
        int taken = 0;
        for (HgConfig.ChestPos pos : spread) {
            if (taken >= take) break;
            Location key = pos.toLocation(w);
            if (placedSet.contains(key)) continue;
            placedSet.add(key);
            if (placeChest(pos, w)) {
                placed++;
                taken++;
            }
        }

        final int fPlaced = placed;
        final int fTake = take;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            int filled = 0;
            Set<Inventory> seen = new HashSet<>();
            for (Location l : placedThisRound) {
                Block b = l.getBlock();
                if (!(b.getState() instanceof Container c)) continue;
                Inventory inv = c.getInventory();
                if (seen.contains(inv)) continue;
                seen.add(inv);
                fillChest(inv);
                filled++;
            }
            plugin.getLogger().info("Сундуки: поставлено " + fPlaced + ", наполнено " + filled
                    + " (центр=" + plugin.cfg().chestsCenter().size()
                    + ", spread=" + plugin.cfg().chestsSpread().size()
                    + ", взято " + fTake + ")");
        }, 2L);

        return placed;
    }

    private boolean placeChest(HgConfig.ChestPos pos, World w) {
        Location l = pos.toLocation(w);
        Block b = l.getBlock();
        Material mat = pos.mat();

        if (pos.blockData() != null && !pos.blockData().isBlank()) {
            try {
                BlockData bd = Bukkit.createBlockData(pos.blockData());
                b.setBlockData(bd, false);
            } catch (Throwable t) {

                b.setType(mat, false);
            }
        } else {
            b.setType(mat, false);
        }
        placedThisRound.add(b.getLocation());
        return true;
    }

    public void removePlaced() {
        for (Location l : placedThisRound) {
            Block b = l.getBlock();

            if (b.getState() instanceof Container) {
                b.setType(Material.AIR, false);
            }
        }
        placedThisRound.clear();
    }

    public void clearAll() {
        for (Location l : placedThisRound) {
            Block b = l.getBlock();
            if (b.getState() instanceof Container c) c.getInventory().clear();
        }
    }

    public boolean isOurContainer(Block b) {
        if (b == null) return false;
        return placedThisRound.contains(b.getLocation());
    }

    public int removeGroundDrops() {
        World w = plugin.cfg().world();
        Location center = plugin.cfg().center();
        if (center == null || w == null) return 0;
        int half = plugin.cfg().borderStartSize() / 2;
        int minX = center.getBlockX() - half, maxX = center.getBlockX() + half;
        int minZ = center.getBlockZ() - half, maxZ = center.getBlockZ() + half;
        int n = 0;
        for (org.bukkit.entity.Entity e : w.getEntities()) {
            if (!(e instanceof org.bukkit.entity.Item) && !(e instanceof org.bukkit.entity.AbstractArrow)) continue;
            Location l = e.getLocation();
            if (l.getBlockX() < minX || l.getBlockX() > maxX) continue;
            if (l.getBlockZ() < minZ || l.getBlockZ() > maxZ) continue;
            e.remove();
            n++;
        }
        plugin.getLogger().info("Удалено лута/стрел с пола: " + n);
        return n;
    }
    public int removeEmptyContainers() {
        int n = 0;
        java.util.Iterator<Location> it = placedThisRound.iterator();
        while (it.hasNext()) {
            Location l = it.next();
            Block b = l.getBlock();
            if (!(b.getState() instanceof Container c)) {
                it.remove();
                continue;
            }
            if (isInventoryEmpty(c.getInventory())) {
                b.setType(Material.AIR, false);
                it.remove();
                n++;
            }
        }
        return n;
    }

    private boolean isInventoryEmpty(Inventory inv) {
        for (ItemStack is : inv.getContents()) {
            if (is != null && is.getType() != Material.AIR) return false;
        }
        return true;
    }

    private void fillChest(Inventory inv) {
        inv.clear();
        List<HgConfig.LootEntry> pool = plugin.cfg().loot();
        if (pool.isEmpty()) return;

        int totalWeight = 0;
        for (HgConfig.LootEntry e : pool) totalWeight += Math.max(1, e.weight());
        if (totalWeight <= 0) return;

        int count = 4 + rng.nextInt(4);
        Set<Integer> usedSlots = new HashSet<>();

        for (int i = 0; i < count; i++) {
            int roll = rng.nextInt(totalWeight);
            HgConfig.LootEntry pick = null;
            for (HgConfig.LootEntry e : pool) {
                roll -= Math.max(1, e.weight());
                if (roll < 0) { pick = e; break; }
            }
            if (pick == null) pick = pool.get(0);

            int amount = pick.min() + (pick.max() > pick.min() ? rng.nextInt(pick.max() - pick.min() + 1) : 0);
            ItemStack stack = new ItemStack(pick.material(), Math.max(1, amount));
            if (pick.damage() > 0 && stack.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable dmg) {
                dmg.setDamage(pick.damage());
                stack.setItemMeta((org.bukkit.inventory.meta.ItemMeta) dmg);
            }

            int slot;
            int tries = 0;
            do {
                slot = rng.nextInt(inv.getSize());
                tries++;
                if (tries > 30) break;
            } while (usedSlots.contains(slot));
            usedSlots.add(slot);

            inv.setItem(slot, stack);
        }
    }
}
