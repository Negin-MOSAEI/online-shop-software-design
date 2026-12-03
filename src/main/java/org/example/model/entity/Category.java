package org.example.model.entity;

import org.example.model.exception.ValidationException;

public class Category {

    private final String id;
    private String name;
    private String description;
    private boolean active = true;

    public Category(String id, String name, String description) {
        if (id == null || id.isBlank()) {
            throw new ValidationException("Category ID cannot be empty.");
        }
        this.id = id.trim();
        updateDetails(name, description);
    }

    public void updateDetails(String name, String description) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Name cannot be empty.");
        }
        if (description == null || description.isBlank()) {
            throw new ValidationException("Description cannot be empty.");
        }
        this.name = name.trim();
        this.description = description.trim();
    }

    public void activate() { active = true; }
    public void deactivate() { active = false; }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public boolean isActive() { return active; }
}
