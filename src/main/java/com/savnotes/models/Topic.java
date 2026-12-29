package com.savnotes.models;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Topic model representing a discussion topic in the SN application.
 * Each topic has a title, description, owner, timestamp, and status.
 */
public class Topic implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String title;
    private String description;
    private String owner; // "Me", "Other", or "Both"
    private LocalDateTime createdAt;
    private boolean archived;
    private LocalDateTime archivedAt;

    // Constructors
    public Topic() {
        this.id = java.util.UUID.randomUUID().toString();
        this.archived = false;
    }

    public Topic(String title, String description, String owner) {
        this();
        this.title = title;
        this.description = description;
        this.owner = owner;
        this.createdAt = LocalDateTime.now();
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
        if (archived) {
            this.archivedAt = LocalDateTime.now();
        } else {
            this.archivedAt = null;
        }
    }

    /**
     * Restores persisted archive state without overwriting stored timestamps.
     */
    public void restoreState(boolean archived, LocalDateTime archivedAt) {
        this.archived = archived;
        this.archivedAt = archived ? archivedAt : null;
    }

    public LocalDateTime getArchivedAt() {
        return archivedAt;
    }

    public void setArchivedAt(LocalDateTime archivedAt) {
        this.archivedAt = archivedAt;
    }

    /**
     * Returns the color indicator for this topic based on owner.
     * "Me" -> pink, "Other" -> blue, "Both" -> purple
     */
    public String getColorIndicator() {
        if (owner == null) {
            return "gray";
        }
        switch (owner) {
            case "Me":
                return "pink";
            case "Other":
                return "blue";
            case "Both":
                return "purple";
            default:
                return "gray";
        }
    }

    /**
     * Returns formatted creation date and time.
     */
    public String getFormattedCreatedAt() {
        if (createdAt == null) return "";
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");
        return createdAt.format(formatter);
    }

    /**
     * Returns abbreviated date string for display.
     */
    public String getFormattedCreatedDate() {
        if (createdAt == null) return "";
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMM dd");
        return createdAt.format(formatter);
    }

    @Override
    public String toString() {
        return "Topic{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", owner='" + owner + '\'' +
                ", archived=" + archived +
                '}';
    }
}
