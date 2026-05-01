package net.ppekkungz;

import org.bukkit.plugin.java.JavaPlugin;

import org.bukkit.command.CommandExecutor;
import org.bukkit.command.TabCompleter;

public class UHCTHBorder extends JavaPlugin implements CommandExecutor, TabCompleter {
    private BorderManager borderManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        borderManager = new BorderManager(this);
        borderManager.loadConfig();

        this.registerCommand("br", new BrCommand(borderManager));

        getLogger().info("UHCTH Border enabled!");
    }

    @Override
    public void onDisable() {
        if (borderManager != null && borderManager.isRunning()) borderManager.stop();
        getLogger().info("UHCTH Border disabled.");
    }
}