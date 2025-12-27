package com.gisapp.model;

import java.io.Serializable;

public class Coordinate implements Serializable {
    private static final long serialVersionUID = 1L;

    private double latitude;
    private double longitude;

    public Coordinate(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }

    public void setLatitude(double latitude) { this.latitude = latitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    // Преобразование в экранные координаты
    public double[] toScreenCoords(double offsetX, double offsetY, double scale) {
        // Базовая точка для отображения (Москва)
        double baseLat = 55.75;
        double baseLon = 37.60;

        double screenX = offsetX + (longitude - baseLon) * scale;
        double screenY = offsetY - (latitude - baseLat) * scale; // Y инвертирован
        return new double[]{screenX, screenY};
    }

    // Расчет расстояния между координатами
    public double calculateDistance(Coordinate other) {
        final int R = 6371; // Земной радиус в км
        double lat1 = Math.toRadians(this.latitude);
        double lat2 = Math.toRadians(other.latitude);
        double dLat = Math.toRadians(other.latitude - this.latitude);
        double dLon = Math.toRadians(other.longitude - this.longitude);

        double a = Math.sin(dLat/2) * Math.sin(dLat/2) +
                Math.cos(lat1) * Math.cos(lat2) *
                        Math.sin(dLon/2) * Math.sin(dLon/2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1-a));

        return R * c;
    }

    // Проверка близости
    public boolean isNear(Coordinate other, double thresholdKm) {
        return calculateDistance(other) <= thresholdKm;
    }

    @Override
    public String toString() {
        return String.format("(%.6f, %.6f)", latitude, longitude);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        Coordinate that = (Coordinate) obj;
        return Double.compare(that.latitude, latitude) == 0 &&
                Double.compare(that.longitude, longitude) == 0;
    }

    @Override
    public int hashCode() {
        int result;
        long temp;
        temp = Double.doubleToLongBits(latitude);
        result = (int) (temp ^ (temp >>> 32));
        temp = Double.doubleToLongBits(longitude);
        result = 31 * result + (int) (temp ^ (temp >>> 32));
        return result;
    }
}