module com.gisapp {
    requires javafx.controls;
    requires javafx.fxml;

    opens com.gisapp to javafx.fxml;
    opens com.gisapp.controller to javafx.fxml;
    opens com.gisapp.model to javafx.base;

    exports com.gisapp;
    exports com.gisapp.controller;
    exports com.gisapp.model;
    exports com.gisapp.service;
}