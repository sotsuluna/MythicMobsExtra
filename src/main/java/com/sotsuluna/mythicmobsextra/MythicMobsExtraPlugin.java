package com.sotsuluna.mythicmobsextra;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class MythicMobsExtraPlugin extends JavaPlugin {

    private NamespacedKey phaseKey;

    @Override
    public void onEnable() {
        this.phaseKey = new NamespacedKey(this, "boss_phase");
        saveDefaultConfig();

        Bukkit.getPluginManager().registerEvents(new MythicMobsListener(this), this);
        Bukkit.getPluginManager().registerEvents(new MobNameplateListener(this), this);

        PluginCommand cmd = getCommand("mme");
        if (cmd != null) {
            MmeCommand handler = new MmeCommand(this);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }

        getLogger().info("MythicMobsExtra enabled! Registered 10 custom mechanics and 5 custom conditions.");
    }

    public NamespacedKey getPhaseKey() {
        return phaseKey;
    }
}
