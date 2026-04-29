package net.cubo.hg;

import net.cubo.hg.command.HgCommand;
import net.cubo.hg.config.HgConfig;
import net.cubo.hg.game.GameManager;
import net.cubo.hg.listener.ChestListener;
import net.cubo.hg.listener.DamageListener;
import net.cubo.hg.listener.DeathListener;
import net.cubo.hg.listener.HorseListener;
import net.cubo.hg.listener.JoinQuitListener;
import org.bukkit.plugin.java.JavaPlugin;

public class HgPlugin extends JavaPlugin {

    private static HgPlugin instance;
    private HgConfig hgConfig;
    private GameManager gameManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        this.hgConfig = new HgConfig(this);
        this.gameManager = new GameManager(this);

        HgCommand hgCmd = new HgCommand(this);
        getCommand("hg").setExecutor(hgCmd);
        getCommand("hg").setTabCompleter(hgCmd);

        getServer().getPluginManager().registerEvents(new DamageListener(this), this);
        getServer().getPluginManager().registerEvents(new DeathListener(this), this);
        getServer().getPluginManager().registerEvents(new JoinQuitListener(this), this);
        getServer().getPluginManager().registerEvents(new ChestListener(this), this);
        getServer().getPluginManager().registerEvents(new HorseListener(this), this);

        getLogger().info("HungerGames загружен. /hg help");
    }

    @Override
    public void onDisable() {
        if (gameManager != null && gameManager.isRunning()) gameManager.forceStop();
    }

    public static HgPlugin get() { return instance; }
    public HgConfig cfg() { return hgConfig; }
    public GameManager game() { return gameManager; }
}
