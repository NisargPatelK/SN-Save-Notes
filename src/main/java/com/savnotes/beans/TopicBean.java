package com.savnotes.beans;

import com.savnotes.models.Topic;
import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Named;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * CDI managed bean for managing topics and dashboard state.
 * This bean handles all frontend interactions including:
 * - Adding and archiving topics
 * - Filtering and searching
 * - Dashboard statistics
 */
@Named("topicBean")
@SessionScoped
public class TopicBean implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<Topic> topics;
    private Topic newTopic;
    private String searchText = "";
    private String filterOwner = "All"; // All, Me, Other, Both
    private String filterStatus = "Pending"; // Pending, Archived, All
    private String successMessage = "";
    private String errorMessage = "";

    public TopicBean() {
        this.topics = new ArrayList<>();
        this.newTopic = new Topic();
        initializeSampleData();
    }

    /**
     * Initialize with sample data for demonstration.
     */
    private void initializeSampleData() {
        topics.add(new Topic("Review Q4 Budget", "Need to finalize budget projections for next quarter", "Me"));
        topics.add(new Topic("Team Building Event", "Plan summer team outing and activities", "Other"));
        topics.add(new Topic("Project Kickoff", "Discuss timeline and deliverables for new initiative", "Both"));
        topics.add(new Topic("Performance Reviews", "Schedule and prepare evaluation meetings", "Me"));
        topics.add(new Topic("Client Feedback", "Gather feedback from recent presentation", "Other"));

        // Add one archived topic for demonstration
        Topic archived = new Topic("Completed Training", "Staff training sessions completed successfully", "Both");
        archived.setArchived(true);
        topics.add(archived);
    }

    /**
     * Get all topics (both pending and archived).
     */
    public List<Topic> getAllTopics() {
        return new ArrayList<>(topics);
    }

    /**
     * Get pending (non-archived) topics.
     */
    public List<Topic> getPendingTopics() {
        return getFilteredTopics(false);
    }

    /**
     * Get archived topics.
     */
    public List<Topic> getArchivedTopics() {
        return topics.stream()
                .filter(Topic::isArchived)
                .collect(Collectors.toList());
    }

    /**
     * Get filtered topics based on current filters and search.
     */
    private List<Topic> getFilteredTopics(boolean archivedOnly) {
        return topics.stream()
                .filter(t -> {
                    // Filter by archived status
                    if (filterStatus.equals("Pending")) {
                        return !t.isArchived();
                    } else if (filterStatus.equals("Archived")) {
                        return t.isArchived();
                    }
                    return true; // "All" status
                })
                .filter(t -> {
                    // Filter by owner
                    if (filterOwner.equals("All")) {
                        return true;
                    }
                    return t.getOwner().equals(filterOwner);
                })
                .filter(t -> {
                    // Filter by search text
                    if (searchText == null || searchText.isEmpty()) {
                        return true;
                    }
                    String search = searchText.toLowerCase();
                    return t.getTitle().toLowerCase().contains(search) ||
                            t.getDescription().toLowerCase().contains(search);
                })
                .collect(Collectors.toList());
    }

    /**
     * Get topics for display in the pending section.
     */
    public List<Topic> getDisplayPendingTopics() {
        return topics.stream()
                .filter(t -> !t.isArchived())
                .filter(t -> filterOwner.equals("All") || t.getOwner().equals(filterOwner))
                .filter(t -> searchText == null || searchText.isEmpty() ||
                        t.getTitle().toLowerCase().contains(searchText.toLowerCase()) ||
                        t.getDescription().toLowerCase().contains(searchText.toLowerCase()))
                .collect(Collectors.toList());
    }

    /**
     * Get topics for display in the archived section.
     */
    public List<Topic> getDisplayArchivedTopics() {
        return topics.stream()
                .filter(Topic::isArchived)
                .filter(t -> filterOwner.equals("All") || t.getOwner().equals(filterOwner))
                .filter(t -> searchText == null || searchText.isEmpty() ||
                        t.getTitle().toLowerCase().contains(searchText.toLowerCase()) ||
                        t.getDescription().toLowerCase().contains(searchText.toLowerCase()))
                .collect(Collectors.toList());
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
            return "All".equals(filterOwner) || topic.getOwner().equals(filterOwner);
        }
        return ("Me".equals(owner) || "Other".equals(owner))
                && owner.equals(topic.getOwner());
    }

    private boolean matchesSearch(Topic topic) {
        return searchText == null || searchText.isEmpty() ||
                topic.getTitle().toLowerCase().contains(searchText.toLowerCase()) ||
                topic.getDescription().toLowerCase().contains(searchText.toLowerCase());
    }

    /**
     * Add a new topic.
     */
    public void addTopic() {
        if (newTopic.getTitle() == null || newTopic.getTitle().trim().isEmpty()) {
            setErrorMessage("Topic title is required");
            return;
        }

        if (newTopic.getOwner() == null) {
            setErrorMessage("Please select who this topic is for");
            return;
        }

        newTopic.setCreatedAt(LocalDateTime.now());
        topics.add(newTopic);
        setSuccessMessage("Topic added successfully!");

        // Reset form
        newTopic = new Topic();
    }

    /**
     * Archive a topic by ID.
     */
    public void archiveTopic(String topicId) {
        Topic topic = findTopicById(topicId);
        if (topic != null) {
            topic.setArchived(true);
            setSuccessMessage("Topic archived successfully!");
        }
    }

    /**
     * Restore an archived topic by ID.
     */
    public void restoreTopic(String topicId) {
        Topic topic = findTopicById(topicId);
        if (topic != null) {
            topic.setArchived(false);
            setSuccessMessage("Topic restored successfully!");
        }
    }

    /**
     * Delete a topic by ID.
     */
    public void deleteTopic(String topicId) {
        Topic topic = findTopicById(topicId);
        if (topic != null) {
            topics.remove(topic);
            setSuccessMessage("Topic deleted successfully!");
        }
    }

    /**
     * Find a topic by ID.
     */
    private Topic findTopicById(String topicId) {
        return topics.stream()
                .filter(t -> t.getId().equals(topicId))
                .findFirst()
                .orElse(null);
    }

    /**
     * Get dashboard statistics.
     */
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

    /**
     * Check if there are no pending topics.
     */
    public boolean hasPendingTopics() {
        return getTotalPendingCount() > 0;
    }

    /**
     * Check if there are no archived topics.
     */
    public boolean hasArchivedTopics() {
        return getArchivedCount() > 0;
    }

    // Getters and Setters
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

    /**
     * Clear messages after displaying.
     */
    public void clearMessages() {
        successMessage = "";
        errorMessage = "";
    }
}
