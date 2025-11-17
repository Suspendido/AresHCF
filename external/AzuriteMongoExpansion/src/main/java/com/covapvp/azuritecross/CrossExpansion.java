package com.covapvp.azuritecross;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import com.mongodb.client.model.Filters;
import org.bson.Document;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class CrossExpansion extends PlaceholderExpansion {

    private final AzuriteCrossPlugin plugin;
    private final String identifier;
    private final long ttl;

    private static class CacheEntry {
        final long expiresAt;
        final int members;
        final int allies;
        final int border;
        CacheEntry(long expiresAt, int members, int allies, int border) {
            this.expiresAt = expiresAt;
            this.members = members;
            this.allies = allies;
            this.border = border;
        }
    }

    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public CrossExpansion(AzuriteCrossPlugin plugin) {
        this.plugin = plugin;
        this.identifier = plugin.getConfig().getString("IDENTIFIER", "azurite");
        this.ttl = plugin.getConfig().getLong("CACHE_TTL", 3000);
    }

    @Override
    public @NotNull String getIdentifier() {
        return identifier;
    }

    @Override
    public @NotNull String getAuthor() {
        return "CovaPvP";
    }

    @Override
    public @NotNull String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        // Expecting format: <Server>_KEY where KEY in {MEMBERS,ALLIES,BORDER}
        int idx = params.lastIndexOf('_');
        if (idx <= 0 || idx >= params.length() - 1) return null;
        String server = params.substring(0, idx);
        String key = params.substring(idx + 1);

        CacheEntry entry = cache.get(server);
        long now = System.currentTimeMillis();
        if (entry == null || entry.expiresAt < now) {
            Document d = plugin.getMongo().getCollectionFor(server).find(Filters.eq("_id", server)).first();
            if (d == null) {
                // negative cache briefly to avoid hammering
                cache.put(server, new CacheEntry(now + ttl, 0, 0, 0));
                return "0";
            }
            entry = new CacheEntry(now + ttl,
                    d.getInteger("members", 0),
                    d.getInteger("allies", 0),
                    d.getInteger("border", 0));
            cache.put(server, entry);
        }

        switch (key.toUpperCase()) {
            case "MEMBERS":
                return String.valueOf(entry.members);
            case "ALLIES":
                return String.valueOf(entry.allies);
            case "BORDER":
                return String.valueOf(entry.border);
            default:
                return null;
        }
    }
}
