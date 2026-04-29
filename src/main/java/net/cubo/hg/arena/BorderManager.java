package net.cubo.hg.arena;

import net.cubo.hg.HgPlugin;
import net.cubo.hg.config.HgConfig;
import org.bukkit.Location;
import org.bukkit.WorldBorder;

import java.util.ArrayList;
import java.util.List;

public class BorderManager {

    private final HgPlugin plugin;

    private final List<Boolean> triggered = new ArrayList<>();

    public BorderManager(HgPlugin plugin) { this.plugin = plugin; }

    public void start() {
        WorldBorder b = plugin.cfg().world().getWorldBorder();
        Location c = plugin.cfg().center();
        if (c != null) b.setCenter(c.getX(), c.getZ());
        b.setSize(plugin.cfg().borderStartSize());
        b.setDamageBuffer(0);
        b.setDamageAmount(0.5);
        b.setWarningDistance(5);
        b.setWarningTime(5);

        triggered.clear();
        for (int i = 0; i < plugin.cfg().borderStages().size(); i++) triggered.add(false);
    }

    public int tickSeconds(int playingSecondsElapsed) {
        WorldBorder b = plugin.cfg().world().getWorldBorder();
        List<HgConfig.BorderStage> stages = plugin.cfg().borderStages();
        for (int i = 0; i < stages.size(); i++) {
            if (i < triggered.size() && triggered.get(i)) continue;
            HgConfig.BorderStage st = stages.get(i);
            if (playingSecondsElapsed >= st.at()) {
                b.setSize(st.size(), st.duration());
                if (i < triggered.size()) triggered.set(i, true);
                plugin.getLogger().info("Бордер: стадия " + (i + 1) + " — до " + st.size() + " блоков за " + st.duration() + " сек");
                return i;
            }
        }
        return -1;
    }

    public void reset() {
        WorldBorder b = plugin.cfg().world().getWorldBorder();
        b.setSize(b.getMaxSize());
        b.setDamageAmount(0.0);
        b.setWarningDistance(5);
        b.setWarningTime(15);
        triggered.clear();
    }
}
