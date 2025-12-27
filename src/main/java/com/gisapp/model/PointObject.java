package com.gisapp.model;

import java.util.Collections;
import java.util.List;

public class PointObject extends GeoObject {
    private Coordinate coordinate;

    public PointObject(String id, String name, String description, Coordinate coordinate) {
        super(id, name, description);
        this.coordinate = coordinate;
    }

    @Override
    public String getType() {
        return "Точечный объект";
    }

    @Override
    public String displayInfo() {
        return String.format("%s: %s (%.6f, %.6f)", getType(), name,
                coordinate.getLatitude(), coordinate.getLongitude());
    }

    public Coordinate getCoordinate() { return coordinate; }
    public void setCoordinate(Coordinate coordinate) { this.coordinate = coordinate; }

    public List<Coordinate> getCoordinates() {
        return Collections.singletonList(coordinate);
    }
}