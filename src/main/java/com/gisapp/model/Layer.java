package com.gisapp.model;

import javafx.scene.paint.Color;
import java.io.Serializable;
import java.io.ObjectOutputStream;
import java.io.ObjectInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class Layer implements Serializable {
    private static final long serialVersionUID = 1L;

    private String name;
    private boolean visible;
    private transient Color color; // transient - не сериализуется
    private String colorString;    // Для сериализации
    private List<GeoObject> objects;
    private int zIndex;

    public Layer(String name, Color color) {
        this.name = name;
        this.visible = true;
        this.objects = new ArrayList<>();
        this.zIndex = 0;
        setColor(color);
    }

    // Метод для восстановления цвета после десериализации
    public void restoreColor() {
        if (color == null && colorString != null) {
            try {
                color = Color.web(colorString);
            } catch (Exception e) {
                color = Color.BLUE; // Цвет по умолчанию
            }
        }
    }

    // Сериализация
    private void writeObject(ObjectOutputStream out) throws IOException {
        out.defaultWriteObject();
        // colorString уже сохранен в setColor()
    }

    // Десериализация
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        restoreColor();
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }

    public Color getColor() {
        restoreColor();
        return color;
    }

    public void setColor(Color color) {
        this.color = color;
        if (color != null) {
            this.colorString = color.toString();
        } else {
            this.colorString = "#0000ff"; // Синий по умолчанию
        }
    }

    public List<GeoObject> getObjects() { return new ArrayList<>(objects); }

    public int getZIndex() { return zIndex; }
    public void setZIndex(int zIndex) { this.zIndex = zIndex; }

    public void addObject(GeoObject object) {
        if (object != null && !objects.contains(object)) {
            objects.add(object);
        }
    }

    public void removeObject(GeoObject object) {
        objects.remove(object);
    }

    public void removeObjectById(String id) {
        objects.removeIf(obj -> obj.getId().equals(id));
    }

    public int getObjectCount() {
        return objects.size();
    }

    public List<GeoObject> searchInLayer(String query) {
        List<GeoObject> results = new ArrayList<>();
        for (GeoObject obj : objects) {
            if (obj.getName().toLowerCase().contains(query.toLowerCase()) ||
                    obj.getDescription().toLowerCase().contains(query.toLowerCase())) {
                results.add(obj);
            }
        }
        return results;
    }

    @Override
    public String toString() {
        return name + " (" + objects.size() + " объектов)";
    }
}