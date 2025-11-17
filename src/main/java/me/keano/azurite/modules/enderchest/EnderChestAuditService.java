package me.keano.azurite.modules.enderchest;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;

import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 9/7/2025
 * Project: Ares
 */

public class EnderChestAuditService {
    private final EnderChestManager manager;
    private final MongoClient client;
    private final MongoDatabase db;
    private final MongoCollection<Document> col;

    public EnderChestAuditService(EnderChestManager manager) {
        this.manager = manager;

        String URI;
        String configURI = manager.getConfig().getString("MONGO.URI");
        if (configURI != null && !configURI.isEmpty()) {
            URI = configURI;
        } else {
            URI = "mongodb://" + (manager.getConfig().getBoolean("MONGO.AUTH.ENABLED") ?
                    manager.getConfig().getString("MONGO.AUTH.USERNAME") + ":" + manager.getConfig().getString("MONGO.AUTH.PASSWORD") + "@" : "") +
                    manager.getConfig().getString("MONGO.SERVER_IP", manager.getConfig().getString("MONGO.HOST", "127.0.0.1:27017"));
        }
        this.client = MongoClients.create(URI);
        String dbName = manager.getConfig().getString("MONGO.DATABASE", "Ares");
        this.db = client.getDatabase(dbName);
        this.col = db.getCollection("enderchest_logs");
    }

    public void log(String action, UUID actor, String actorName, UUID owner, int size, int itemCount, String hash) {
        Document doc = new Document("ts", System.currentTimeMillis())
                .append("action", action)
                .append("actor", actor == null ? null : actor.toString())
                .append("actorName", actorName)
                .append("owner", owner == null ? null : owner.toString())
                .append("size", size)
                .append("count", itemCount)
                .append("hash", hash);
        col.insertOne(doc);
    }

    public static String sha1(String base64) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] bytes = md.digest(base64.getBytes());
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            return "";
        }
    }

    public void close() { client.close(); }

    public java.util.List<Document> findLastByOwner(UUID owner, int limit) {
        java.util.List<Document> out = new java.util.ArrayList<>();
        if (owner == null) return out;
        col.find(new Document("owner", owner.toString()))
                .sort(new Document("ts", -1))
                .limit(Math.max(1, limit))
                .into(out);
        return out;
    }
}
