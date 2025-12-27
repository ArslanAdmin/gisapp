package com.gisapp.model;

import java.util.ArrayList;
import java.util.List;

public class LineObject extends GeoObject {
    private List<Coordinate> coordinates;
    private double length;

    public LineObject(String id, String name, String description, List<Coordinate> coordinates) {
        super(id, name, description);
        this.coordinates = coordinates;
        calculateLength();
    }

    private void calculateLength() {
        if (coordinates.size() < 2) {
            this.length = 0;
            return;
        }

        double totalLength = 0;
        for (int i = 0; i < coordinates.size() - 1; i++) {
            Coordinate c1 = coordinates.get(i);
            Coordinate c2 = coordinates.get(i + 1);
            totalLength += haversineDistance(c1, c2);
        }
        this.length = totalLength;
    }

    private double haversineDistance(Coordinate c1, Coordinate c2) {
        final int R = 6371; // Earth radius in km
        double lat1 = Math.toRadians(c1.getLatitude());
        double lat2 = Math.toRadians(c2.getLatitude());
        double dLat = Math.toRadians(c2.getLatitude() - c1.getLatitude());
        double dLon = Math.toRadians(c2.getLongitude() - c1.getLongitude());

        double a = Math.sin(dLat/2) * Math.sin(dLat/2) +
                Math.cos(lat1) * Math.cos(lat2) *
                        Math.sin(dLon/2) * Math.sin(dLon/2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1-a));

        return R * c;
    }

    @Override
    public String getType() {
        return "Линейный объект";
    }

    @Override
    public String displayInfo() {
        return String.format("%s: %s, Длина: %.2f км, Точки: %d",
                getType(), name, length, coordinates.size());
    }

    public List<Coordinate> getCoordinates() { return coordinates; }
    public double getLength() { return length; }
}