package com.gisapp.service;

import com.gisapp.model.GeoObject;
import com.gisapp.model.Layer;
import java.io.*;
import java.util.List;
import java.util.ArrayList;

public class SerializationService {

    // Класс для сериализации всего проекта
    public static class ProjectData implements Serializable {
        private static final long serialVersionUID = 1L;

        private List<Layer> layers;
        private String activeLayerName;

        public ProjectData(List<Layer> layers, String activeLayerName) {
            this.layers = layers;
            this.activeLayerName = activeLayerName;
        }

        public List<Layer> getLayers() {
            return layers != null ? new ArrayList<>(layers) : new ArrayList<>();
        }

        public String getActiveLayerName() {
            return activeLayerName != null ? activeLayerName : "";
        }
    }

    // Сохраняем весь проект (слои + объекты)
    public void saveProject(GeoService geoService, String filename) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(
                new FileOutputStream(filename))) {
            ProjectData project = new ProjectData(
                    geoService.getLayers(),
                    geoService.getActiveLayer() != null ? geoService.getActiveLayer().getName() : ""
            );
            oos.writeObject(project);
        }
    }

    // Загружаем весь проект
    public ProjectData loadProject(String filename) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(
                new FileInputStream(filename))) {
            return (ProjectData) ois.readObject();
        }
    }

    public void saveToFile(List<GeoObject> objects, String filename) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(
                new FileOutputStream(filename))) {
            oos.writeObject(objects);
        }
    }

    @SuppressWarnings("unchecked")
    public List<GeoObject> loadFromFile(String filename) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(
                new FileInputStream(filename))) {
            return (List<GeoObject>) ois.readObject();
        }
    }
}