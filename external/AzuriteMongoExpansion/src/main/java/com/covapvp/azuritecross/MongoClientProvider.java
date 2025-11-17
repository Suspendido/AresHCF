package com.covapvp.azuritecross;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;

public class MongoClientProvider {

    private final AzuriteCrossPlugin plugin;
    private MongoClient client;
    // Global client; per-server DB is selected dynamically

    public MongoClientProvider(AzuriteCrossPlugin plugin) {
        this.plugin = plugin;
    }

    public void init() {
        String uri = plugin.getConfig().getString("MONGO.URI", "");
        if (uri != null && !uri.isEmpty()) {
            client = MongoClients.create(uri);
        } else {
            boolean auth = plugin.getConfig().getBoolean("MONGO.AUTH.ENABLED", false);
            String host = plugin.getConfig().getString("MONGO.HOST", "127.0.0.1:27017");
            if (auth) {
                String user = plugin.getConfig().getString("MONGO.AUTH.USERNAME", "");
                String pass = plugin.getConfig().getString("MONGO.AUTH.PASSWORD", "");
                uri = "mongodb://" + user + ":" + pass + "@" + host;
            } else {
                uri = "mongodb://" + host;
            }
            client = MongoClients.create(uri);
        }

        // No fixed database/collection here; resolved per server on demand
    }

    public MongoCollection<Document> getCollectionFor(String server) {
        if (server == null || server.isEmpty()) server = "default";
        String dbName = plugin.getConfig().getString("DATABASES." + server,
                plugin.getConfig().getString("DEFAULT_DATABASE",
                        plugin.getConfig().getString("MONGO.DATABASE", "Ares")));
        String coll = plugin.getConfig().getString("COLLECTION", "azurite_map");
        MongoDatabase db = client.getDatabase(dbName);
        return db.getCollection(coll);
    }

    public void close() {
        if (client != null) client.close();
    }
}
