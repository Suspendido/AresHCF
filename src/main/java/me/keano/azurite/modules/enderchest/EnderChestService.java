package me.keano.azurite.modules.enderchest;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;

import java.util.UUID;

/**
 * This source can't be redistributed without
 * authorization of the owner
 *
 * @author: RodriDevs © 2025
 * Date: 9/7/2025
 * Project: Ares
 */

public class EnderChestService {
    private final EnderChestManager manager;
    private final MongoClient client;
    private final MongoDatabase db;
    private final MongoCollection<Document> col;

    public EnderChestService(EnderChestManager manager) {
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
        this.col = db.getCollection("enderchests");
    }

    public EnderChestProfile load(UUID owner) {
        Document d = col.find(Filters.eq("_id", owner.toString())).first();
        return EnderChestProfile.from(d);
    }

    public void save(EnderChestProfile profile) {
        col.replaceOne(Filters.eq("_id", profile.getOwner().toString()), profile.toDocument(), new ReplaceOptions().upsert(true));
    }

    public void close() {
        client.close();
    }
}

