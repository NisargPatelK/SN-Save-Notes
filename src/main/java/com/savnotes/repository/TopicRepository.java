package com.savnotes.repository;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import com.savnotes.db.MongoConnection;
import com.savnotes.models.Topic;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.bson.Document;
import org.bson.conversions.Bson;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Persistence repository for discussion topics backed by MongoDB.
 */
@ApplicationScoped
public class TopicRepository {

    @Inject
    private MongoConnection mongoConnection;

    public boolean isAvailable() {
        return mongoConnection != null && mongoConnection.isConfigured();
    }

    public String getConfigurationError() {
        if (mongoConnection == null) {
            return "Database connection service is unavailable.";
        }
        return mongoConnection.getConfigurationError();
    }

    public List<Topic> findAll() {
        MongoCollection<Document> collection = requireCollection();
        List<Topic> results = new ArrayList<>();
        for (Document doc : collection.find().sort(Sorts.descending("createdAt"))) {
            results.add(fromDocument(doc));
        }
        return results;
    }

    public void insert(Topic topic) {
        MongoCollection<Document> collection = requireCollection();
        collection.insertOne(toDocument(topic));
    }

    public boolean updateArchived(String topicId, boolean archived, LocalDateTime archivedAt) {
        MongoCollection<Document> collection = requireCollection();
        Bson archiveDateUpdate = archived
                ? Updates.set("archivedAt", toDate(archivedAt))
                : Updates.unset("archivedAt");

        UpdateResult result = collection.updateOne(
                Filters.eq("_id", topicId),
                Updates.combine(Updates.set("archived", archived), archiveDateUpdate)
        );
        return result.getMatchedCount() > 0;
    }

    public boolean deleteById(String topicId) {
        MongoCollection<Document> collection = requireCollection();
        DeleteResult result = collection.deleteOne(Filters.eq("_id", topicId));
        return result.getDeletedCount() > 0;
    }

    private MongoCollection<Document> requireCollection() {
        if (mongoConnection == null || !mongoConnection.isConfigured()) {
            String message = mongoConnection != null && mongoConnection.getConfigurationError() != null
                    ? mongoConnection.getConfigurationError()
                    : "Database is not configured.";
            throw new IllegalStateException(message);
        }
        return mongoConnection.getTopicsCollection();
    }

    private static Document toDocument(Topic topic) {
        Document doc = new Document("_id", topic.getId())
                .append("title", topic.getTitle())
                .append("description", topic.getDescription() != null ? topic.getDescription() : "")
                .append("owner", topic.getOwner())
                .append("createdAt", toDate(topic.getCreatedAt()))
                .append("archived", topic.isArchived());
        if (topic.getArchivedAt() != null) {
            doc.append("archivedAt", toDate(topic.getArchivedAt()));
        }
        return doc;
    }

    private static Topic fromDocument(Document doc) {
        Topic topic = new Topic();
        topic.setId(doc.getString("_id"));
        topic.setTitle(doc.getString("title"));
        topic.setDescription(doc.getString("description"));
        topic.setOwner(doc.getString("owner"));
        topic.setCreatedAt(fromDate(doc.getDate("createdAt")));
        Boolean archived = doc.getBoolean("archived");
        topic.restoreState(Boolean.TRUE.equals(archived), fromDate(doc.getDate("archivedAt")));
        return topic;
    }

    private static Date toDate(LocalDateTime value) {
        LocalDateTime effective = value != null ? value : LocalDateTime.now();
        return Date.from(effective.atZone(ZoneId.systemDefault()).toInstant());
    }

    private static LocalDateTime fromDate(Date date) {
        if (date == null) {
            return null;
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(date.getTime()), ZoneId.systemDefault());
    }
}
