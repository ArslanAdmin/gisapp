package com.gisapp.service;

import com.gisapp.model.*;
import javafx.scene.paint.Color;
import java.util.*;
import java.util.stream.Collectors;

public class GeoService {
    private List<GeoObject> geoObjects = new ArrayList<>();
    private List<Layer> layers = new ArrayList<>();
    private Layer activeLayer;

    public GeoService() {
        createDefaultLayers();
    }

    private void createDefaultLayers() {
        // Создаем стандартные слои с правильными цветами
        layers.add(new Layer("Дороги", Color.YELLOW));
        layers.add(new Layer("Здания", Color.ORANGE));
        layers.add(new Layer("Водные объекты", Color.BLUE));
        layers.add(new Layer("Растительность", Color.GREEN));
        layers.add(new Layer("Точки интереса", Color.PURPLE));

        activeLayer = layers.get(0);
    }

    // Метод для восстановления из проекта
    public void restoreFromProject(SerializationService.ProjectData project) {
        if (project != null) {
            this.layers = project.getLayers();
            this.geoObjects.clear();

            // Восстанавливаем все объекты из слоев
            for (Layer layer : layers) {
                geoObjects.addAll(layer.getObjects());
            }

            // Восстанавливаем активный слой
            String activeName = project.getActiveLayerName();
            if (activeName != null && !activeName.isEmpty()) {
                setActiveLayer(activeName);
            } else if (!layers.isEmpty()) {
                activeLayer = layers.get(0);
            }

            // Восстанавливаем цвета слоев
            for (Layer layer : layers) {
                layer.restoreColor();
            }
        }
    }

    //  Управление слоями
    public List<Layer> getLayers() {
        return new ArrayList<>(layers);
    }

    public void addLayer(String name, Color color) {
        Layer layer = new Layer(name, color);
        layer.setZIndex(layers.size());
        layers.add(layer);
    }

    public void removeLayer(String name) {
        Layer layer = getLayer(name);
        if (layer != null) {
            // Перемещаем объекты из удаляемого слоя в активный
            if (activeLayer != null && activeLayer != layer) {
                activeLayer.getObjects().addAll(layer.getObjects());
            }
            layers.remove(layer);
        }
    }

    public Layer getLayer(String name) {
        return layers.stream()
                .filter(l -> l.getName().equals(name))
                .findFirst()
                .orElse(null);
    }

    public void setActiveLayer(String name) {
        Layer layer = getLayer(name);
        if (layer != null) {
            activeLayer = layer;
        }
    }

    public Layer getActiveLayer() {
        return activeLayer;
    }

    public void toggleLayerVisibility(String name) {
        Layer layer = getLayer(name);
        if (layer != null) {
            layer.setVisible(!layer.isVisible());
        }
    }

    //  Управление объектами с учетом слоев
    public void addGeoObject(GeoObject object) {
        if (activeLayer != null) {
            activeLayer.addObject(object);
            geoObjects.add(object);
        } else {
            geoObjects.add(object);
        }
    }

    public void addGeoObjectToLayer(GeoObject object, String layerName) {
        Layer layer = getLayer(layerName);
        if (layer != null) {
            layer.addObject(object);
            geoObjects.add(object);
        }
    }

    public void removeGeoObject(String id) {
        geoObjects.removeIf(obj -> obj.getId().equals(id));
        // Удаляем из всех слоев
        for (Layer layer : layers) {
            layer.removeObjectById(id);
        }
    }

    public List<GeoObject> getAllObjects() {
        return new ArrayList<>(geoObjects);
    }

    public List<GeoObject> getVisibleObjects() {
        List<GeoObject> visible = new ArrayList<>();
        for (Layer layer : layers) {
            if (layer.isVisible()) {
                visible.addAll(layer.getObjects());
            }
        }
        return visible;
    }

    public List<GeoObject> getObjectsByLayer(String layerName) {
        Layer layer = getLayer(layerName);
        return layer != null ? new ArrayList<>(layer.getObjects()) : new ArrayList<>();
    }

    //  Поиск и анализ
    public List<GeoObject> searchByName(String name) {
        return geoObjects.stream()
                .filter(obj -> obj.getName().toLowerCase().contains(name.toLowerCase()))
                .collect(Collectors.toList());
    }

    public List<GeoObject> filterByType(String type) {
        return geoObjects.stream()
                .filter(obj -> obj.getType().equals(type))
                .collect(Collectors.toList());
    }

    // Поиск объектов в радиусе
    public List<GeoObject> findObjectsInRadius(Coordinate center, double radiusKm) {
        List<GeoObject> results = new ArrayList<>();
        for (GeoObject obj : geoObjects) {
            List<Coordinate> coords = getCoordinatesFromObject(obj);
            for (Coordinate coord : coords) {
                if (coord.isNear(center, radiusKm)) {
                    results.add(obj);
                    break;
                }
            }
        }
        return results;
    }

    // Найти ближайший объект
    public GeoObject findNearestObject(Coordinate point) {
        if (geoObjects.isEmpty()) return null;

        GeoObject nearest = null;
        double minDistance = Double.MAX_VALUE;

        for (GeoObject obj : geoObjects) {
            List<Coordinate> coords = getCoordinatesFromObject(obj);
            for (Coordinate coord : coords) {
                double distance = point.calculateDistance(coord);
                if (distance < minDistance) {
                    minDistance = distance;
                    nearest = obj;
                }
            }
        }
        return nearest;
    }

    // Расчет плотности объектов
    public double calculateObjectDensity(double areaKm2) {
        if (areaKm2 <= 0) return 0;
        return getVisibleObjects().size() / areaKm2;
    }

    //  Вспомогательные методы
    private List<Coordinate> getCoordinatesFromObject(GeoObject obj) {
        if (obj instanceof PointObject) {
            return Collections.singletonList(((PointObject) obj).getCoordinate());
        } else if (obj instanceof LineObject) {
            return ((LineObject) obj).getCoordinates();
        } else if (obj instanceof PolygonObject) {
            return ((PolygonObject) obj).getCoordinates();
        }
        return Collections.emptyList();
    }

    //  Математические методы
    public double calculateWeightedScore() {
        if (geoObjects.isEmpty()) return 0;

        double totalScore = 0;
        int count = 0;

        for (GeoObject obj : geoObjects) {
            double score = 0;
            if (obj instanceof PointObject) {
                score = 1.0;
            } else if (obj instanceof LineObject) {
                score = 2.0 + ((LineObject) obj).getLength() / 100;
            } else if (obj instanceof PolygonObject) {
                score = 3.0 + ((PolygonObject) obj).getArea() / 50;
            }
            totalScore += score;
            count++;
        }

        return count > 0 ? totalScore / count : 0;
    }

    public Map<String, List<GeoObject>> clusterByType() {
        return geoObjects.stream()
                .collect(Collectors.groupingBy(GeoObject::getType));
    }
    // Метод для получения статистики по типам объектов
    public Map<String, Long> getObjectStatistics() {
        Map<String, Long> stats = new HashMap<>();

        long pointCount = getAllObjects().stream()
                .filter(o -> o instanceof PointObject)
                .count();
        long lineCount = getAllObjects().stream()
                .filter(o -> o instanceof LineObject)
                .count();
        long polygonCount = getAllObjects().stream()
                .filter(o -> o instanceof PolygonObject)
                .count();

        stats.put("Точки", pointCount);
        stats.put("Линии", lineCount);
        stats.put("Полигоны", polygonCount);

        return stats;
    }
}