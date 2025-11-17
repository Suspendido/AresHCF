package com.covapvp.azuritecross;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public class AzuriteCrossPlugin extends JavaPlugin {

    private MongoClientProvider mongo;
    private CrossExpansion expansion;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
            getLogger().severe("PlaceholderAPI not found! Disabling.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        this.mongo = new MongoClientProvider(this);
        this.mongo.init();

        this.expansion = new CrossExpansion(this);
        this.expansion.register();

        getLogger().info("Azurite Mongo Expansion enabled.");
    }

    @Override
    public void onDisable() {
        if (this.expansion != null) {
            this.expansion.unregister();
        }
        if (this.mongo != null) {
            this.mongo.close();
        }
    }

    public MongoClientProvider getMongo() {
        return mongo;
    }
}

