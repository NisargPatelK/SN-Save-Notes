package com.savnotes.beans;

import com.savnotes.models.Topic;
import com.savnotes.repository.TopicRepository;
import jakarta.enterprise.context.SessionScoped;
import jakarta.faces.context.FacesContext;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * CDI managed bean for managing topics and dashboard state backed by MongoDB.
 */
@Named("topicBean")
@SessionScoped
public class TopicBean implements Serializable {
    private static final long serialVersionUID = 1L;

    @Inject
    private transient TopicRepository topicRepository;

    private List<Topic> topics = new ArrayList<>();
    private Topic newTopic = new Topic();
    private String searchText = "";
    private String filterOwner = "All"; // All, Me, Other, Both
    private String filterStatus = "Pending"; // Pending, Archived, All
    private String successMessage = "";
    private String errorMessage = "";

    /**
     * Refreshes topics before view rendering and clears stale messages on non-postback GETs.
     */
    public void onPreRender() {
        FacesContext context = FacesContext.getCurrentInstance();
        if (context != null && !context.isPostback()) {
            clearMessages();
        }
        loadTopicsFromDb();
    }

    private void loadTopicsFromDb() {
        if (topicRepository == null || !topicRepository.isAvailable()) {
            this.topics = new ArrayList<>();
            if (isBlank(this.errorMessage) && topicRepository != null && !isBlank(topicRepository.getConfigurationError())) {
                this.errorMessage = topicRepository.getConfigurationError();
            }
            return;
        }

        try {
            this.topics = topicRepository.findAll();
        } catch (Exception ex) {
            this.topics = new ArrayList<>();
            if (isBlank(this.errorMessage)) {
                String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
                if (msg.contains("internal_error")) {
                    this.errorMessage = "Could not connect to MongoDB Atlas (TLS handshake rejected). Verify that your current IP address is allowed in Atlas Network Access. Details: " + msg;
                } else {
                    this.errorMessage = "Could not load topics from MongoDB: " + msg;
                }
            }
        }
    }

    public List<Topic> getAllTopics() {
        return new ArrayList<>(topics);
    }

    public List<Topic> getPendingTopics() {
        return topics.stream()
                .filter(t -> !t.isArchived())
                .collect(Collectors.toList());
    }

    public List<Topic> getArchivedTopics() {
        return topics.stream()
                .filter(Topic::isArchived)
                .collect(Collectors.toList());
    }

    public List<Topic> getDisplayPendingTopics() {
        return getDisplayPendingTopicsFor("All");
    }

    public List<Topic> getDisplayArchivedTopics() {
        return getDisplayArchivedTopicsFor("All");
    }

    public List<Topic> getDisplayPendingTopicsFor(String owner) {
        return topics.stream()
                .filter(t -> !t.isArchived())
                .filter(t -> isVisibleToOwner(t, owner))
                .filter(this::matchesSearch)
                .collect(Collectors.toList());
    }

    public List<Topic> getDisplayArchivedTopicsFor(String owner) {
        return topics.stream()
                .filter(Topic::isArchived)
                .filter(t -> isVisibleToOwner(t, owner))
                .filter(this::matchesSearch)
                .collect(Collectors.toList());
    }

    public int getPendingCountForPerson(String owner) {
        if ("All".equals(owner)) {
            return getTotalPendingCount();
        }
        if (!"Me".equals(owner) && !"Other".equals(owner)) {
            return 0;
        }
        return (int) topics.stream()
                .filter(t -> !t.isArchived())
                .filter(t -> owner.equals(t.getOwner()))
                .count();
    }

    public int getArchivedCountFor(String owner) {
        if ("All".equals(owner)) {
            return getArchivedCount();
        }
        if (!"Me".equals(owner) && !"Other".equals(owner)) {
            return 0;
        }
        return (int) topics.stream()
                .filter(Topic::isArchived)
                .filter(t -> owner.equals(t.getOwner()))
                .count();
    }

    private boolean isVisibleToOwner(Topic topic, String owner) {
        if ("All".equals(owner)) {
            return "All".equals(filterOwner) || (topic.getOwner() != null && topic.getOwner().equals(filterOwner));
        }
        return ("Me".equals(owner) || "Other".equals(owner))
                && owner.equals(topic.getOwner());
    }

    private boolean matchesSearch(Topic topic) {
        if (isBlank(searchText)) {
            return true;
        }
        String query = searchText.trim().toLowerCase(Locale.ROOT);
        String title = topic.getTitle() != null ? topic.getTitle().toLowerCase(Locale.ROOT) : "";
        String description = topic.getDescription() != null ? topic.getDescription().toLowerCase(Locale.ROOT) : "";
        return title.contains(query) || description.contains(query);
    }

    public void addTopic() {
        clearMessages();

        if (topicRepository == null || !topicRepository.isAvailable()) {
            setErrorMessage(topicRepository != null ? topicRepository.getConfigurationError() : "Database is not configured.");
            return;
        }

        if (newTopic.getTitle() == null || newTopic.getTitle().trim().isEmpty()) {
            setErrorMessage("Topic title is required.");
            return;
        }

        if (isBlank(newTopic.getOwner())) {
            setErrorMessage("Please select an owner for this topic.");
            return;
        }

        newTopic.setTitle(newTopic.getTitle().trim());
        newTopic.setDescription(newTopic.getDescription() != null ? newTopic.getDescription().trim() : "");
        newTopic.setCreatedAt(LocalDateTime.now());

        try {
            topicRepository.insert(newTopic);
            setSuccessMessage("Topic saved.");
            newTopic = new Topic();
            loadTopicsFromDb();
        } catch (Exception ex) {
            setErrorMessage("Failed to save topic: " + ex.getMessage());
        }
    }

    public void archiveTopic(String topicId) {
        clearMessages();
        if (topicRepository == null || !topicRepository.isAvailable()) {
            setErrorMessage(topicRepository != null ? topicRepository.getConfigurationError() : "Database is not configured.");
            return;
        }
        try {
            if (topicRepository.updateArchived(topicId, true, LocalDateTime.now())) {
                setSuccessMessage("Topic archived.");
            } else {
                setErrorMessage("Topic was not found.");
            }
            loadTopicsFromDb();
        } catch (Exception ex) {
            setErrorMessage("Failed to archive topic: " + ex.getMessage());
        }
    }

    public void restoreTopic(String topicId) {
        clearMessages();
        if (topicRepository == null || !topicRepository.isAvailable()) {
            setErrorMessage(topicRepository != null ? topicRepository.getConfigurationError() : "Database is not configured.");
            return;
        }
        try {
            if (topicRepository.updateArchived(topicId, false, null)) {
                setSuccessMessage("Topic restored.");
            } else {
                setErrorMessage("Topic was not found.");
            }
            loadTopicsFromDb();
        } catch (Exception ex) {
            setErrorMessage("Failed to restore topic: " + ex.getMessage());
        }
    }

    public void deleteTopic(String topicId) {
        clearMessages();
        if (topicRepository == null || !topicRepository.isAvailable()) {
            setErrorMessage(topicRepository != null ? topicRepository.getConfigurationError() : "Database is not configured.");
            return;
        }
        try {
            if (topicRepository.deleteById(topicId)) {
                setSuccessMessage("Topic deleted.");
            } else {
                setErrorMessage("Topic was not found.");
            }
            loadTopicsFromDb();
        } catch (Exception ex) {
            setErrorMessage("Failed to delete topic: " + ex.getMessage());
        }
    }

    public int getTotalPendingCount() {
        return (int) topics.stream().filter(t -> !t.isArchived()).count();
    }

    public int getMyTopicsCount() {
        return (int) topics.stream()
                .filter(t -> !t.isArchived() && "Me".equals(t.getOwner()))
                .count();
    }

    public int getOtherPersonTopicsCount() {
        return (int) topics.stream()
                .filter(t -> !t.isArchived() && "Other".equals(t.getOwner()))
                .count();
    }

    public int getBothTopicsCount() {
        return (int) topics.stream()
                .filter(t -> !t.isArchived() && "Both".equals(t.getOwner()))
                .count();
    }

    public int getArchivedCount() {
        return (int) topics.stream().filter(Topic::isArchived).count();
    }

    public boolean hasPendingTopics() {
        return getTotalPendingCount() > 0;
    }

    public boolean hasArchivedTopics() {
        return getArchivedCount() > 0;
    }

    public boolean isDatabaseConfigured() {
        return topicRepository != null && topicRepository.isAvailable();
    }

    public Topic getNewTopic() {
        return newTopic;
    }

    public void setNewTopic(Topic newTopic) {
        this.newTopic = newTopic;
    }

    public String getSearchText() {
        return searchText;
    }

    public void setSearchText(String searchText) {
        this.searchText = searchText;
    }

    public String getFilterOwner() {
        return filterOwner;
    }

    public void setFilterOwner(String filterOwner) {
        this.filterOwner = filterOwner;
    }

    public String getFilterStatus() {
        return filterStatus;
    }

    public void setFilterStatus(String filterStatus) {
        this.filterStatus = filterStatus;
    }

    public String getSuccessMessage() {
        return successMessage;
    }

    public void setSuccessMessage(String successMessage) {
        this.successMessage = successMessage;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public void clearMessages() {
        successMessage = "";
        errorMessage = "";
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
