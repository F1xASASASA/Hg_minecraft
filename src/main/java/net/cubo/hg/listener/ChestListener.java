package net.cubo.hg.listener;

import net.cubo.hg.HgPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public class ChestListener implements Listener {

    private final HgPlugin plugin;

    public ChestListener(HgPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!plugin.game().isPlaying()) return;
        Inventory inv = e.getInventory();
        if (!isLootable(inv)) return;
        if (!isEmpty(inv)) return;

        Bukkit.getScheduler().runTask(plugin, () -> destroyContainer(inv));
    }

    private boolean isLootable(Inventory inv) {
        InventoryHolder h = inv.getHolder();
        if (h instanceof Chest) return true;
        if (h instanceof DoubleChest) return true;
        if (h instanceof org.bukkit.block.Barrel) return true;
        return false;
    }

    private boolean isEmpty(Inventory inv) {
        for (ItemStack is : inv.getContents()) {
            if (is != null && is.getType() != Material.AIR) return false;
        }
        return true;
    }

    private void destroyContainer(Inventory inv) {
        InventoryHolder h = inv.getHolder();
        if (h instanceof DoubleChest dc) {
            if (dc.getLeftSide() instanceof Chest left  && plugin.game().loot().isOurContainer(left.getBlock()))
                setAir(left.getBlock());
            if (dc.getRightSide() instanceof Chest right && plugin.game().loot().isOurContainer(right.getBlock()))
                setAir(right.getBlock());
        } else if (h instanceof Chest c) {
            if (plugin.game().loot().isOurContainer(c.getBlock())) setAir(c.getBlock());
        } else if (h instanceof org.bukkit.block.Barrel b) {
            if (plugin.game().loot().isOurContainer(b.getBlock())) setAir(b.getBlock());
        }
    }

    private void setAir(Block b) {

        if (b.getState() instanceof org.bukkit.block.Container c) {
            if (!isEmpty(c.getInventory())) return;
        }
        b.setType(Material.AIR, false);
    }
}
