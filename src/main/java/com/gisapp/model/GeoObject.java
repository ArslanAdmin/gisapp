package com.gisapp.model;

import java.io.Serializable;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public abstract class GeoObject implements Serializable {
    private static final long serialVersionUID = 1L;

    protected String id;
    protected String name;
    protected String description;
    protected Map<String, String> additionalProperties = new HashMap<>();

    public GeoObject(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    public abstract String getType();
    public abstract String displayInfo();


    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public void setProperty(String key, String value) {
        if (key != null && !key.trim().isEmpty()) {
            additionalProperties.put(key.trim(), value != null ? value : "");
        }
    }

    public String getProperty(String key) {
        return additionalProperties.get(key);
    }

    public Map<String, String> getProperties() {
        return new HashMap<>(additionalProperties);
    }

    public void removeProperty(String key) {
        additionalProperties.remove(key);
    }

    public boolean hasProperty(String key) {
        return additionalProperties.containsKey(key);
    }

    // Методы для сериализации/десериализации дополнительных свойств
    private void writeObject(java.io.ObjectOutputStream out) throws java.io.IOException {
        out.defaultWriteObject();
        out.writeObject(additionalProperties);
    }

    @SuppressWarnings("unchecked")
    private void readObject(java.io.ObjectInputStream in)
            throws java.io.IOException, ClassNotFoundException {
        in.defaultReadObject();
        Object props = in.readObject();
        if (props instanceof Map) {
            this.additionalProperties = (Map<String, String>) props;
        } else {
            this.additionalProperties = new HashMap<>();
        }
    }
}