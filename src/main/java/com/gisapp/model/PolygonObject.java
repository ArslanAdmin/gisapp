package com.gisapp.model;

import java.util.List;

public class PolygonObject extends GeoObject {
    private List<Coordinate> coordinates;
    private double area;

    public PolygonObject(String id, String name, String description, List<Coordinate> coordinates) {
        super(id, name, description);
        this.coordinates = coordinates;
        calculateArea();
    }

    private void calculateArea() {
        if (coordinates.size() < 3) {
            this.area = 0;
            return;
        }

        double sum = 0;
        int n = coordinates.size();

        for (int i = 0; i < n; i++) {
            Coordinate c1 = coordinates.get(i);
            Coordinate c2 = coordinates.get((i + 1) % n);
            sum += Math.toRadians(c1.getLongitude()) * Math.toRadians(c2.getLatitude())
                    - Math.toRadians(c2.getLongitude()) * Math.toRadians(c1.getLatitude());
        }


        double earthRadiusKm = 6371.0;
        this.area = Math.abs(sum) * earthRadiusKm * earthRadiusKm / 2.0;
        if (this.area < 0.001) {
            this.area = this.area * 1000000;
        }
    }

    @Override
    public String getType() {
        return "Полигональный объект";
    }

    @Override
    public String displayInfo() {
        String areaUnit = "кв.км";
        double displayArea = area;
        if (area < 0.01) {
            displayArea = area * 100; // в гектарах
            areaUnit = "га";
        } else if (area < 0.001) {
            displayArea = area * 1000000; // в квадратных метрах
            areaUnit = "кв.м";
        }

        return String.format("%s: %s, Площадь: %.2f %s, Вершины: %d",
                getType(), name, displayArea, areaUnit, coordinates.size());
    }

    public List<Coordinate> getCoordinates() {
        return coordinates;
    }

    public double getArea() {
        return area;
    }

    public void updateCoordinates(List<Coordinate> newCoordinates) {
        this.coordinates = newCoordinates;
        calculateArea();
    }
}