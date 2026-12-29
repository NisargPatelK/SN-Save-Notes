package com.savnotes.db;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.ServerApi;
import com.mongodb.ServerApiVersion;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import org.bson.Document;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Application-scoped MongoDB Atlas connection holder.
 * Reads MONGODB_URI and optional MONGODB_DB from environment variables,
 * JVM system properties, or a local gitignored .env file.
 */
@ApplicationScoped
public class MongoConnection {
    private static final String DEFAULT_DATABASE = "savenotes";
    private static final String TOPICS_COLLECTION = "topics";

    private MongoClient mongoClient;
    private MongoDatabase database;
    private String configurationError;

    @PostConstruct
    public void init() {
        Map<String, String> dotEnv = loadDotEnv();
        String uri = resolveSetting("MONGODB_URI", "mongodb.uri", dotEnv);
        if (uri == null || uri.isBlank()) {
            this.configurationError = "Database not configured. Set MONGODB_URI (environment variable or .env file).";
            return;
        }

        try {
            ConnectionString connString = new ConnectionString(uri.trim());
            String dbName = resolveSetting("MONGODB_DB", "mongodb.db", dotEnv);
            if (dbName == null || dbName.isBlank()) {
                dbName = connString.getDatabase();
            }
            if (dbName == null || dbName.isBlank()) {
                dbName = DEFAULT_DATABASE;
            }

            ServerApi serverApi = ServerApi.builder()
                    .version(ServerApiVersion.V1)
                    .build();

            MongoClientSettings settings = MongoClientSettings.builder()
                    .applyConnectionString(connString)
                    .serverApi(serverApi)
                    .applyToClusterSettings(builder ->
                            builder.serverSelectionTimeout(5, TimeUnit.SECONDS))
                    .applyToSocketSettings(builder ->
                            builder.connectTimeout(5, TimeUnit.SECONDS)
                                    .readTimeout(10, TimeUnit.SECONDS))
                    .build();

            this.mongoClient = MongoClients.create(settings);
            this.database = this.mongoClient.getDatabase(dbName.trim());
            this.configurationError = null;
        } catch (Exception ex) {
            this.configurationError = "Invalid MONGODB_URI configuration: " + ex.getMessage();
            closeClientQuietly();
        }
    }

    public boolean isConfigured() {
        return database != null && configurationError == null;
    }

    public String getConfigurationError() {
        return configurationError;
    }

    public MongoCollection<Document> getTopicsCollection() {
        if (!isConfigured()) {
            return null;
        }
        return database.getCollection(TOPICS_COLLECTION);
    }

    @PreDestroy
    public void shutdown() {
        closeClientQuietly();
    }

    private void closeClientQuietly() {
        if (mongoClient != null) {
            try {
                mongoClient.close();
            } catch (Exception ignored) {
                // Ignore close failures during shutdown.
            }
            mongoClient = null;
            database = null;
        }
    }

    private static String resolveSetting(String envKey, String propKey, Map<String, String> dotEnv) {
        String value = System.getenv(envKey);
        if (value != null && !value.isBlank()) {
            return value.trim();
        }
        value = System.getProperty(propKey);
        if (value != null && !value.isBlank()) {
            return value.trim();
        }
        value = dotEnv.get(envKey);
        return value != null && !value.isBlank() ? value.trim() : null;
    }

    private static Map<String, String> loadDotEnv() {
        Map<String, String> values = new HashMap<>();
        for (String fileName : List.of(".env", ".env.local")) {
            Path path = Paths.get(fileName);
            if (!Files.isRegularFile(path)) {
                continue;
            }
            try {
                List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
                for (String rawLine : lines) {
                    String line = rawLine.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    int eq = line.indexOf('=');
                    if (eq <= 0) {
                        continue;
                    }
                    String key = line.substring(0, eq).trim();
                    String val = stripWrappingQuotes(line.substring(eq + 1).trim());
                    values.putIfAbsent(key, val);
                }
            } catch (IOException ignored) {
                // Fall back to environment variables / system properties.
            }
        }
        return values;
    }

    private static String stripWrappingQuotes(String value) {
        if (value.length() >= 2) {
            boolean doubleQuoted = value.startsWith("\"") && value.endsWith("\"");
            boolean singleQuoted = value.startsWith("'") && value.endsWith("'");
            if (doubleQuoted || singleQuoted) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }
}
