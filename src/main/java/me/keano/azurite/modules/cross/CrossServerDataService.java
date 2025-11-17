package me.keano.azurite.modules.cross;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import me.keano.azurite.HCF;
import me.keano.azurite.modules.framework.Manager;
import org.bson.Document;

/**
 * Lightweight cross-server data writer/reader backed by MongoDB.
 * Stores values per Bungee server name so other servers/plugins can read them.
 */
public class CrossServerDataService extends Manager {

    private MongoClient client;
    private MongoCollection<Document> mapCollection;
    private boolean mongoEnabled;

    public CrossServerDataService(HCF instance) {
        super(instance);
        this.mongoEnabled = false;
        this.load();
    }

    private void load() {
        // Only initialize when STORAGE_TYPE = MONGO
        if (!getConfig().getString("STORAGE_TYPE").equalsIgnoreCase("MONGO")) {
            return;
        }

        String URI;
        String configURI = getConfig().getString("MONGO.URI");
        if (configURI.isEmpty()) {
            URI = configURI;
        } else {
            URI = "mongodb://" + (getConfig().getBoolean("MONGO.AUTH.ENABLED") ?
                    getConfig().getString("MONGO.AUTH.USERNAME") + ":" + getConfig().getString("MONGO.AUTH.PASSWORD") + "@" : "") +
                    getConfig().getString("MONGO.SERVER_IP");
        }

        this.client = MongoClients.create(URI);
        MongoDatabase db = client.getDatabase(getConfig().getString("MONGO.DATABASE"));
        this.mapCollection = db.getCollection("azurite_map");
        this.mongoEnabled = true;
    }

    @Override
    public void enable() {
        // no-op
    }

    @Override
    public void disable() {
        if (client != null) {
            client.close();
        }
    }

    public boolean isMongoEnabled() {
        return mongoEnabled;
    }

    public String getLocalServerName() {
        String cfg = getConfig().getString("SERVER_NAME");
        return (cfg != null && !cfg.isEmpty()) ? cfg : getInstance().getServer().getServerName();
    }

    public void upsertMapValues(String server, int members, int allies, int border) {
        if (!mongoEnabled) return;
        if (server == null || server.isEmpty()) server = getLocalServerName();

        Document doc = new Document("_id", server)
                .append("server", server)
                .append("members", members)
                .append("allies", allies)
                .append("border", border)
                .append("updatedAt", System.currentTimeMillis());

        mapCollection.replaceOne(Filters.eq("_id", server), doc, new ReplaceOptions().upsert(true));
    }

    public Values fetchMapValues(String server) {
        if (!mongoEnabled) return null;
        if (server == null || server.isEmpty()) server = getLocalServerName();
        Document d = mapCollection.find(Filters.eq("_id", server)).first();
        if (d == null) return null;
        return new Values(d.getInteger("members", 0), d.getInteger("allies", 0), d.getInteger("border", 0));
    }

    public static final class Values {
        public final int members;
        public final int allies;
        public final int border;

        public Values(int members, int allies, int border) {
            this.members = members;
            this.allies = allies;
            this.border = border;
        }
    }
}

