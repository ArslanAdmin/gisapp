package com.gisapp.controller;

import com.gisapp.model.*;
import com.gisapp.service.GeoService;
import com.gisapp.service.SerializationService;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Callback;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

public class MainController {

    @FXML private Canvas canvas;
    @FXML private ListView<String> objectListView;
    @FXML private ListView<String> layerListView;
    @FXML private TextField searchField;
    @FXML private TextArea infoTextArea;
    @FXML private TextField nameField;
    @FXML private Label coordinatesLabel;
    @FXML private Label statusLabel;
    @FXML private Label weightedScoreLabel;
    @FXML private ComboBox<String> layerComboBox;
    @FXML private Button selectButton;
    @FXML private Button pointButton;
    @FXML private Button lineButton;
    @FXML private Button polygonButton;
    @FXML private Button analyzeButton;

    private GeoService geoService = new GeoService();
    private SerializationService serializationService = new SerializationService();

    private ObservableList<String> objectNames = FXCollections.observableArrayList();
    private ObservableList<String> layerNames = FXCollections.observableArrayList();

    // Параметры отображения
    private double offsetX = 400;
    private double offsetY = 300;
    private double scale = 10000;

    // Для движения карты
    private double lastMouseX, lastMouseY;
    private boolean isDragging = false;

    // Для рисования
    private String currentTool = "SELECT";
    private List<Coordinate> currentDrawing = new ArrayList<>();
    private GeoObject selectedObject = null;

    @FXML
    public void initialize() {
        setupUI();// Настройка пользовательского интерфейса
        setupCanvasEvents();// Настройка обработчиков событий на канвасе
        updateAll();// Первоначальное обновление всех данных
        drawAllObjects();// Первоначальная отрисовка объектов
        setToolSelect();// Установка инструмента "Выбор" по умолчанию
        setupAnalyzeButton();// Настройка кнопки анализа

        // Настройка размеров канваса при изменении окна
        canvas.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                canvas.widthProperty().bind(((javafx.scene.layout.BorderPane)canvas.getParent()).widthProperty().subtract(20));
                canvas.heightProperty().bind(((javafx.scene.layout.BorderPane)canvas.getParent()).heightProperty().subtract(20));
                canvas.widthProperty().addListener((ob, oldVal, newVal) -> drawAllObjects());
                canvas.heightProperty().addListener((ob, oldVal, newVal) -> drawAllObjects());
            }
        });
    }

    private void setupUI() {
        updateLayerComboBox();// Заполняет выпадающий список слоев
        updateLayerList();// Обновляет список слоев
        updateObjectList();// Обновляет список объектов

        // Настройка списка слоев с чекбоксами
        layerListView.setCellFactory(param -> new ListCell<String>() {
            private final CheckBox checkBox = new CheckBox();

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                // Кастомная отрисовка элемента списка с чекбоксом
                // При изменении состояния чекбокса меняется видимость слоя
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    // Извлекаем имя слоя
                    String layerName = item.replace("✓ ", "").replace("✗ ", "").split(" \\(")[0];
                    Layer layer = geoService.getLayer(layerName);

                    if (layer != null) {
                        checkBox.setText(layer.getName() + " (" + layer.getObjectCount() + ")");
                        checkBox.setSelected(layer.isVisible());

                        // Обработчик изменения состояния чекбокса
                        checkBox.selectedProperty().addListener((obs, oldVal, newVal) -> {
                            layer.setVisible(newVal);
                            drawAllObjects();
                            updateLayerList();
                        });

                        setGraphic(checkBox);
                        setText(null);
                    }
                }
            }
        });

        // Обработчик выбора объекта
        objectListView.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldVal, newVal) -> {
                    if (newVal != null && !newVal.isEmpty()) {
                        showObjectInfo(newVal);
                        // Обновляем выделенный объект
                        String objName = newVal.replace("► ", "").split(" \\[")[0];
                        selectedObject = geoService.getAllObjects().stream()
                                .filter(obj -> obj.getName().equals(objName))
                                .findFirst()
                                .orElse(null);
                        drawAllObjects();
                    }
                });

        // Обработчик выбора слоя
        layerListView.setOnMouseClicked(event -> {
            String selected = layerListView.getSelectionModel().getSelectedItem();
            if (selected != null) {
                String layerName = selected.replace("✓ ", "").replace("✗ ", "").split(" \\(")[0];
                geoService.setActiveLayer(layerName);
                updateLayerComboBox();
                updateObjectList();
                statusLabel.setText("Активный слой: " + layerName);
            }
        });
    }

    private void setupAnalyzeButton() {
        analyzeButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-font-weight: bold;");
        analyzeButton.setTooltip(new Tooltip("Открыть сводку и анализ данных"));
    }

    private void setupCanvasEvents() {
        // Обработка мыши на канвасе
        canvas.setOnMousePressed(event -> {
            lastMouseX = event.getX();
            lastMouseY = event.getY();

            if (event.getButton() == MouseButton.SECONDARY || event.isMiddleButtonDown()) {
                // Правая кнопка - движение карты
                isDragging = true;
                canvas.setCursor(javafx.scene.Cursor.MOVE);
            } else if (event.getButton() == MouseButton.PRIMARY) {
                // Левая кнопка - работа с инструментами
                Coordinate coord = screenToGeo(event.getX(), event.getY());

                if (currentTool.equals("SELECT")) {
                    // Выбор объекта
                    selectedObject = geoService.findNearestObject(coord);
                    if (selectedObject != null) {
                        updateObjectList();
                        showObjectInfo(selectedObject.getName());
                        drawAllObjects();
                    }
                } else {
                    // Добавление точки для рисования
                    handleDrawingClick(coord, event);
                }
            }

            updateCoordinatesLabel(event.getX(), event.getY());
        });
        // Обработка перетаскивания мыши
        canvas.setOnMouseDragged(event -> {
            double deltaX = event.getX() - lastMouseX;
            double deltaY = event.getY() - lastMouseY;

            if (isDragging) {
                // Движение карты при зажатой правой кнопке
                offsetX += deltaX;
                offsetY += deltaY;
                drawAllObjects();
            }

            lastMouseX = event.getX();
            lastMouseY = event.getY();
            updateCoordinatesLabel(event.getX(), event.getY());
        });

        canvas.setOnMouseReleased(event -> {
            if (isDragging) {
                isDragging = false;
                canvas.setCursor(javafx.scene.Cursor.DEFAULT);
            }
        });

        canvas.setOnMouseMoved(event -> {
            updateCoordinatesLabel(event.getX(), event.getY());
        });

        // Двойной клик для завершения рисования
        canvas.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && event.getButton() == MouseButton.PRIMARY) {
                if (currentTool.equals("LINE") && currentDrawing.size() >= 2) {
                    finishDrawing();
                } else if (currentTool.equals("POLYGON") && currentDrawing.size() >= 3) {
                    finishDrawing();
                }
            }
        });

        // Масштабирование колесиком
        canvas.setOnScroll(event -> {
            double zoomFactor = 1.1;
            if (event.getDeltaY() < 0) {
                zoomFactor = 1.0 / zoomFactor;
            }

            // Масштабируем относительно курсора
            double mouseX = event.getX();
            double mouseY = event.getY();

            // Преобразуем координаты курсора в мировые
            Coordinate mouseCoord = screenToGeo(mouseX, mouseY);

            // Меняем масштаб
            scale *= zoomFactor;
            scale = Math.max(1000, Math.min(50000, scale));

            // Пересчитываем смещение чтобы курсор остался на той же точке
            double[] newScreen = geoToScreen(mouseCoord.getLatitude(), mouseCoord.getLongitude());
            offsetX += mouseX - newScreen[0];
            offsetY += mouseY - newScreen[1];

            drawAllObjects();
            event.consume();
        });
    }

    private void handleDrawingClick(Coordinate coord, MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) return;

        switch (currentTool) {
            case "POINT":
                currentDrawing.clear();
                currentDrawing.add(coord);
                finishDrawing();
                break;

            case "LINE":
                currentDrawing.add(coord);
                drawAllObjects();
                statusLabel.setText("Линия: добавлена точка " + currentDrawing.size());
                break;

            case "POLYGON":
                currentDrawing.add(coord);
                drawAllObjects();
                statusLabel.setText("Полигон: добавлена вершина " + currentDrawing.size());
                break;
        }
    }

    // ========== ИНСТРУМЕНТЫ ==========
    @FXML
    private void setToolSelect() {
        currentTool = "SELECT";
        setActiveButton(selectButton);
        currentDrawing.clear();
        statusLabel.setText("Режим: Выделение объектов");
        canvas.setCursor(javafx.scene.Cursor.DEFAULT);
    }

    @FXML
    private void setToolPoint() {
        currentTool = "POINT";
        setActiveButton(pointButton);
        currentDrawing.clear();
        statusLabel.setText("Режим: Добавление точки - кликните на карте");
        canvas.setCursor(javafx.scene.Cursor.CROSSHAIR);
    }

    @FXML
    private void setToolLine() {
        currentTool = "LINE";
        setActiveButton(lineButton);
        currentDrawing.clear();
        statusLabel.setText("Режим: Создание линии - кликайте точки, двойной клик - завершить");
        canvas.setCursor(javafx.scene.Cursor.CROSSHAIR);
    }

    @FXML
    private void setToolPolygon() {
        currentTool = "POLYGON";
        setActiveButton(polygonButton);
        currentDrawing.clear();
        statusLabel.setText("Режим: Создание полигона - кликайте вершины, двойной клик - завершить");
        canvas.setCursor(javafx.scene.Cursor.CROSSHAIR);
    }

    private void setActiveButton(Button active) {
        Button[] tools = {selectButton, pointButton, lineButton, polygonButton, analyzeButton};
        for (Button btn : tools) {
            if (btn != null) {
                btn.setStyle("");
            }
        }
        if (active != null) {
            active.setStyle("-fx-background-color: #2196F3; -fx-text-fill: white; -fx-font-weight: bold;");
        }
    }

    // ========== АНАЛИЗ ДАННЫХ ==========
    @FXML
    private void showDataAnalysis() {
        // Создаем диалоговое окно
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Анализ данных");
        dialog.setHeaderText("Сводка и анализ географических объектов");

        // Кнопка закрытия
        ButtonType closeButton = new ButtonType("Закрыть", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(closeButton);

        // Создаем основную панель
        VBox mainPane = new VBox(10);
        mainPane.setPadding(new Insets(10));
        mainPane.setStyle("-fx-background-color: white;");

        // Панель статистики
        VBox statsPanel = createSimpleStatisticsPanel();
        mainPane.getChildren().add(statsPanel);

        // Таблица данных
        VBox dataPanel = createSimpleDataTablePanel();
        mainPane.getChildren().add(dataPanel);

        // Устанавливаем содержимое
        dialog.getDialogPane().setContent(mainPane);

        // Устанавливаем размеры
        dialog.getDialogPane().setPrefSize(650, 700);

        // Показываем диалог
        dialog.showAndWait();
    }

    private VBox createSimpleStatisticsPanel() {
        VBox statsPanel = new VBox(10);
        statsPanel.setPadding(new Insets(10));
        statsPanel.setStyle("-fx-background-color: #f8f9fa; -fx-border-color: #dee2e6; -fx-border-radius: 5;");

        Label title = new Label("СТАТИСТИКА ПРОЕКТА");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        // Собираем статистику
        List<GeoObject> allObjects = geoService.getAllObjects();
        List<Layer> allLayers = geoService.getLayers();

        // Подсчет по типам
        long pointCount = allObjects.stream().filter(o -> o instanceof PointObject).count();
        long lineCount = allObjects.stream().filter(o -> o instanceof LineObject).count();
        long polygonCount = allObjects.stream().filter(o -> o instanceof PolygonObject).count();

        // Создаем сетку для статистики
        GridPane grid = new GridPane();
        grid.setHgap(20);
        grid.setVgap(10);
        grid.setPadding(new Insets(10, 0, 10, 0));

        // Общая статистика
        grid.add(createStatLabel("Всего объектов:"), 0, 0);
        grid.add(createStatValue(String.valueOf(allObjects.size())), 1, 0);

        grid.add(createStatLabel("Точечные объекты:"), 0, 1);
        grid.add(createStatValue(String.valueOf(pointCount)), 1, 1);

        grid.add(createStatLabel("Линейные объекты:"), 0, 2);
        grid.add(createStatValue(String.valueOf(lineCount)), 1, 2);

        grid.add(createStatLabel("Полигональные объекты:"), 0, 3);
        grid.add(createStatValue(String.valueOf(polygonCount)), 1, 3);

        grid.add(createStatLabel("Всего слоев:"), 2, 0);
        grid.add(createStatValue(String.valueOf(allLayers.size())), 3, 0);

        grid.add(createStatLabel("Взвешенный показатель:"), 2, 1);
        grid.add(createStatValue(String.format("%.2f", geoService.calculateWeightedScore())), 3, 1);

        statsPanel.getChildren().addAll(title, grid);

        return statsPanel;
    }

    private Label createStatLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold; -fx-text-fill: #495057;");
        return label;
    }

    private Label createStatValue(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #212529; -fx-font-weight: bold;");
        return label;
    }

    private VBox createSimpleDataTablePanel() {
        VBox dataPanel = new VBox(10);
        dataPanel.setPadding(new Insets(10));

        // Заголовок
        Label title = new Label("СПИСОК ОБЪЕКТОВ");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        // Таблица данных
        TableView<Map<String, String>> tableView = new TableView<>();
        tableView.setPrefHeight(300);
        tableView.setStyle("-fx-font-size: 12px;");

        // Создаем столбцы
        TableColumn<Map<String, String>, String> nameCol = new TableColumn<>("Название");
        nameCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().get("name")));
        nameCol.setPrefWidth(150);
        nameCol.setStyle("-fx-alignment: CENTER_LEFT;");

        TableColumn<Map<String, String>, String> typeCol = new TableColumn<>("Тип");
        typeCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().get("type")));
        typeCol.setPrefWidth(120);
        typeCol.setStyle("-fx-alignment: CENTER;");

        TableColumn<Map<String, String>, String> layerCol = new TableColumn<>("Слой");
        layerCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().get("layer")));
        layerCol.setPrefWidth(120);
        layerCol.setStyle("-fx-alignment: CENTER;");

        TableColumn<Map<String, String>, String> descCol = new TableColumn<>("Описание");
        descCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(data.getValue().get("description")));
        descCol.setPrefWidth(250);
        descCol.setStyle("-fx-alignment: CENTER_LEFT;");

        tableView.getColumns().addAll(nameCol, typeCol, layerCol, descCol);

        // Заполняем таблицу данными
        ObservableList<Map<String, String>> tableData = FXCollections.observableArrayList();
        List<GeoObject> allObjects = geoService.getAllObjects();

        for (GeoObject obj : allObjects) {
            Map<String, String> row = new HashMap<>();
            row.put("name", obj.getName());
            row.put("type", obj.getType());

            // Обрезаем описание если слишком длинное
            String description = obj.getDescription() != null ? obj.getDescription() : "";
            if (description.length() > 50) {
                description = description.substring(0, 47) + "...";
            }
            row.put("description", description);

            // Находим слой объекта
            String layerName = "Неизвестно";
            for (Layer layer : geoService.getLayers()) {
                if (layer.getObjects().contains(obj)) {
                    layerName = layer.getName();
                    break;
                }
            }
            row.put("layer", layerName);

            tableData.add(row);
        }

        tableView.setItems(tableData);

        // Добавляем подсказку о сортировке
        Label hintLabel = new Label("Для сортировки кликните на заголовок столбца");
        hintLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #666; -fx-font-style: italic;");

        // Добавляем количество объектов
        Label countLabel = new Label("Всего объектов в таблице: " + tableData.size());
        countLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #495057;");

        dataPanel.getChildren().addAll(title, hintLabel, tableView, countLabel);

        return dataPanel;
    }

    private void finishDrawing() {
        if (currentDrawing.isEmpty()) {
            statusLabel.setText("Нет точек для создания объекта");
            return;
        }

        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            name = "Объект " + (geoService.getAllObjects().size() + 1);
        }

        String layer = layerComboBox.getValue();
        if (layer == null || layer.isEmpty()) {
            statusLabel.setText("Сначала выберите слой!");
            return;
        }

        GeoObject newObject = null;
        String id = "OBJ_" + System.currentTimeMillis();

        try {
            switch (currentTool) {
                case "POINT":
                    if (currentDrawing.size() == 1) {
                        newObject = new PointObject(id, name, "Созданная точка", currentDrawing.get(0));
                    }
                    break;

                case "LINE":
                    if (currentDrawing.size() >= 2) {
                        newObject = new LineObject(id, name, "Созданная линия", new ArrayList<>(currentDrawing));
                    }
                    break;

                case "POLYGON":
                    if (currentDrawing.size() >= 3) {
                        // Копируем координаты
                        List<Coordinate> polygonCoords = new ArrayList<>(currentDrawing);

                        // Для полигона добавляем первую точку в конец для замыкания
                        if (!polygonCoords.get(0).equals(polygonCoords.get(polygonCoords.size() - 1))) {
                            polygonCoords.add(new Coordinate(
                                    polygonCoords.get(0).getLatitude(),
                                    polygonCoords.get(0).getLongitude()
                            ));
                        }

                        newObject = new PolygonObject(id, name, "Созданный полигон", polygonCoords);

                        // Проверяем площадь
                        PolygonObject poly = (PolygonObject) newObject;
                        if (poly.getArea() < 0.000001) {
                            statusLabel.setText("Полигон слишком мал или некорректен");
                            return;
                        }
                    }
                    break;
            }

            if (newObject != null) {
                geoService.addGeoObjectToLayer(newObject, layer);
                statusLabel.setText("Добавлен " + newObject.getType() + ": " + name);
                currentDrawing.clear();
                updateAll();
                drawAllObjects();
                setToolSelect();
            } else {
                statusLabel.setText("Недостаточно точек для создания объекта");
            }
        } catch (Exception e) {
            statusLabel.setText("Ошибка создания объекта: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ========== ОТРИСОВКА ==========
    private void drawAllObjects() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());

        // Рисуем сетку
        drawGrid(gc);

        // Рисуем объекты из ВИДИМЫХ слоев
        List<Layer> layers = geoService.getLayers().stream()
                .sorted(Comparator.comparingInt(Layer::getZIndex))
                .collect(Collectors.toList());

        for (Layer layer : layers) {
            if (!layer.isVisible()) continue;

            Color color = layer.getColor();
            for (GeoObject obj : layer.getObjects()) {
                drawGeoObject(gc, obj, color, obj == selectedObject);
            }
        }

        // Рисуем временный объект (в процессе рисования)
        if (!currentDrawing.isEmpty()) {
            drawTemporaryObject(gc);
        }
    }

    private void drawGrid(GraphicsContext gc) {
        gc.setStroke(Color.LIGHTGRAY);
        gc.setLineWidth(0.5);

        // Центр координат
        double centerX = offsetX;
        double centerY = offsetY;

        // Рисуем сетку
        int gridSize = 50;
        for (double x = centerX % gridSize; x < canvas.getWidth(); x += gridSize) {
            gc.strokeLine(x, 0, x, canvas.getHeight());
        }

        for (double y = centerY % gridSize; y < canvas.getHeight(); y += gridSize) {
            gc.strokeLine(0, y, canvas.getWidth(), y);
        }

        // Центральные оси
        gc.setStroke(Color.GRAY);
        gc.setLineWidth(1);
        gc.strokeLine(centerX, 0, centerX, canvas.getHeight()); // Вертикальная ось
        gc.strokeLine(0, centerY, canvas.getWidth(), centerY); // Горизонтальная ось
    }

    private void drawGeoObject(GraphicsContext gc, GeoObject obj, Color color, boolean selected) {
        gc.setStroke(selected ? Color.RED : color);
        gc.setFill(color.deriveColor(0, 1, 1, 0.3));
        gc.setLineWidth(selected ? 3 : 2);

        if (obj instanceof PointObject) {
            PointObject point = (PointObject) obj;
            double[] screen = geoToScreen(
                    point.getCoordinate().getLatitude(),
                    point.getCoordinate().getLongitude()
            );

            double x = screen[0];
            double y = screen[1];
            double radius = selected ? 6 : 4;

            gc.fillOval(x - radius, y - radius, radius * 2, radius * 2);
            gc.strokeOval(x - radius, y - radius, radius * 2, radius * 2);

            // Подпись
            gc.setFill(Color.BLACK);
            gc.setFont(new javafx.scene.text.Font("Arial", 12));
            gc.fillText(point.getName(), x + 10, y - 10);

        } else if (obj instanceof LineObject) {
            LineObject line = (LineObject) obj;
            List<Coordinate> coords = line.getCoordinates();

            if (coords.size() >= 2) {
                gc.beginPath();
                for (int i = 0; i < coords.size(); i++) {
                    Coordinate coord = coords.get(i);
                    double[] screen = geoToScreen(coord.getLatitude(), coord.getLongitude());

                    if (i == 0) {
                        gc.moveTo(screen[0], screen[1]);
                    } else {
                        gc.lineTo(screen[0], screen[1]);
                    }
                }
                gc.stroke();

                // Показываем длину для выделенной линии
                if (selected) {
                    double[] center = calculateLineCenter(coords);
                    if (center != null) {
                        double[] screenCenter = geoToScreen(center[0], center[1]);
                        gc.setFill(Color.BLACK);
                        gc.setFont(new javafx.scene.text.Font("Arial", 11));
                        gc.fillText(String.format("Длина: %.2f км", line.getLength()),
                                screenCenter[0] - 30, screenCenter[1]);
                    }
                }
            }

        } else if (obj instanceof PolygonObject) {
            PolygonObject polygon = (PolygonObject) obj;
            List<Coordinate> coords = polygon.getCoordinates();

            if (coords.size() >= 3) {
                gc.beginPath();
                for (int i = 0; i < coords.size(); i++) {
                    Coordinate coord = coords.get(i);
                    double[] screen = geoToScreen(coord.getLatitude(), coord.getLongitude());

                    if (i == 0) {
                        gc.moveTo(screen[0], screen[1]);
                    } else {
                        gc.lineTo(screen[0], screen[1]);
                    }
                }
                gc.closePath();
                gc.fill();
                gc.stroke();

                // Показываем площадь для выделенного полигона
                if (selected) {
                    double[] center = calculatePolygonCenter(coords);
                    if (center != null) {
                        double[] screenCenter = geoToScreen(center[0], center[1]);
                        gc.setFill(Color.BLACK);
                        gc.setFont(new javafx.scene.text.Font("Arial", 11));

                        // Форматируем площадь в зависимости от размера
                        double area = polygon.getArea();
                        String areaText;
                        if (area < 0.01) {
                            areaText = String.format("Площадь: %.0f кв.м", area * 1000000);
                        } else if (area < 1) {
                            areaText = String.format("Площадь: %.2f га", area * 100);
                        } else {
                            areaText = String.format("Площадь: %.2f кв.км", area);
                        }

                        gc.fillText(areaText, screenCenter[0] - 40, screenCenter[1]);
                    }
                }
            }
        }
    }

    // Метод для расчета центра полигона
    private double[] calculatePolygonCenter(List<Coordinate> coords) {
        if (coords.isEmpty()) return null;

        double sumLat = 0;
        double sumLon = 0;
        int count = 0;

        for (Coordinate coord : coords) {
            sumLat += coord.getLatitude();
            sumLon += coord.getLongitude();
            count++;
        }

        return new double[] {sumLat / count, sumLon / count};
    }

    // Метод для расчета центра линии
    private double[] calculateLineCenter(List<Coordinate> coords) {
        if (coords.isEmpty()) return null;

        if (coords.size() == 1) {
            return new double[] {coords.get(0).getLatitude(), coords.get(0).getLongitude()};
        }

        // Берем среднюю точку
        int middleIndex = coords.size() / 2;
        Coordinate middle = coords.get(middleIndex);
        return new double[] {middle.getLatitude(), middle.getLongitude()};
    }

    private void drawTemporaryObject(GraphicsContext gc) {
        gc.setStroke(Color.RED);
        gc.setFill(Color.RED.deriveColor(0, 1, 1, 0.5));
        gc.setLineWidth(2);
        gc.setLineDashes(5);

        if (currentDrawing.isEmpty()) return;

        // Рисуем точки
        for (Coordinate coord : currentDrawing) {
            double[] screen = geoToScreen(coord.getLatitude(), coord.getLongitude());
            gc.fillOval(screen[0] - 3, screen[1] - 3, 6, 6);
            gc.strokeOval(screen[0] - 6, screen[1] - 6, 12, 12);
        }

        // Рисуем линии между точками
        if (currentDrawing.size() > 1) {
            gc.beginPath();
            for (int i = 0; i < currentDrawing.size(); i++) {
                Coordinate coord = currentDrawing.get(i);
                double[] screen = geoToScreen(coord.getLatitude(), coord.getLongitude());

                if (i == 0) {
                    gc.moveTo(screen[0], screen[1]);
                } else {
                    gc.lineTo(screen[0], screen[1]);
                }
            }

            // Если это полигон, замыкаем
            if (currentTool.equals("POLYGON") && currentDrawing.size() >= 3) {
                Coordinate first = currentDrawing.get(0);
                double[] firstScreen = geoToScreen(first.getLatitude(), first.getLongitude());
                gc.lineTo(firstScreen[0], firstScreen[1]);
            }

            gc.stroke();
        }

        gc.setLineDashes(null);
    }

    // ========== ПРЕОБРАЗОВАНИЕ КООРДИНАТ ==========
    private double[] geoToScreen(double latitude, double longitude) {
        // Преобразуем географические координаты в экранные
        double screenX = offsetX + (longitude - 37.6) * scale;
        double screenY = offsetY - (latitude - 55.75) * scale; // Y инвертирован
        return new double[]{screenX, screenY};
    }

    private Coordinate screenToGeo(double x, double y) {
        // Преобразуем экранные координаты в географические
        double longitude = 37.6 + (x - offsetX) / scale;
        double latitude = 55.75 - (y - offsetY) / scale; // Y инвертирован
        return new Coordinate(latitude, longitude);
    }

    private void updateCoordinatesLabel(double x, double y) {
        Coordinate coord = screenToGeo(x, y);
        coordinatesLabel.setText(String.format("Широта: %.6f, Долгота: %.6f",
                coord.getLatitude(), coord.getLongitude()));
    }

    // ========== ОБНОВЛЕНИЕ UI ==========
    private void updateAll() {
        updateLayerList();
        updateLayerComboBox();
        updateObjectList();
        weightedScoreLabel.setText(String.format("Взвешенный показатель: %.2f",
                geoService.calculateWeightedScore()));
    }

    private void updateLayerList() {
        layerNames.clear();
        for (Layer layer : geoService.getLayers()) {
            String visibility = layer.isVisible() ? "✓ " : "✗ ";
            layerNames.add(visibility + layer.getName() +
                    " (" + layer.getObjectCount() + ")");
        }
        layerListView.setItems(layerNames);
    }

    private void updateLayerComboBox() {
        String current = layerComboBox.getValue();
        layerComboBox.getItems().clear();
        for (Layer layer : geoService.getLayers()) {
            layerComboBox.getItems().add(layer.getName());
        }
        if (current != null && layerComboBox.getItems().contains(current)) {
            layerComboBox.setValue(current);
        } else if (!layerComboBox.getItems().isEmpty()) {
            layerComboBox.setValue(layerComboBox.getItems().get(0));
        }
    }

    private void updateObjectList() {
        objectNames.clear();
        Layer activeLayer = geoService.getActiveLayer();
        List<GeoObject> objects = activeLayer != null ?
                activeLayer.getObjects() : geoService.getAllObjects();

        for (GeoObject obj : objects) {
            String prefix = (obj == selectedObject) ? "► " : "";
            objectNames.add(prefix + obj.getName() + " [" + obj.getType() + "]");
        }
        objectListView.setItems(objectNames);
    }

    private void showObjectInfo(String selectedName) {
        if (selectedName == null || selectedName.isEmpty()) {
            infoTextArea.clear();
            return;
        }

        // Ищем объект по имени
        String cleanName = selectedName.replace("► ", "").split(" \\[")[0];
        for (GeoObject obj : geoService.getAllObjects()) {
            if (obj.getName().equals(cleanName)) {
                StringBuilder info = new StringBuilder();
                info.append("=== ИНФОРМАЦИЯ ОБ ОБЪЕКТЕ ===\n\n");
                info.append("Название: ").append(obj.getName()).append("\n");
                info.append("Тип: ").append(obj.getType()).append("\n");
                info.append("Описание: ").append(obj.getDescription()).append("\n");
                info.append("\n").append(obj.displayInfo()).append("\n");

                // Показываем дополнительные свойства, если они есть
                Map<String, String> properties = obj.getProperties();
                if (!properties.isEmpty()) {
                    info.append("\n=== ДОПОЛНИТЕЛЬНЫЕ СВОЙСТВА ===\n");
                    for (Map.Entry<String, String> entry : properties.entrySet()) {
                        info.append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
                    }
                }

                // Показываем координаты
                if (obj instanceof PointObject) {
                    PointObject point = (PointObject) obj;
                    info.append("\n=== КООРДИНАТЫ ===\n");
                    info.append(String.format("Широта: %.6f\n", point.getCoordinate().getLatitude()));
                    info.append(String.format("Долгота: %.6f", point.getCoordinate().getLongitude()));
                } else if (obj instanceof LineObject) {
                    LineObject line = (LineObject) obj;
                    info.append("\n=== КООРДИНАТЫ ТОЧЕК ===\n");
                    for (int i = 0; i < line.getCoordinates().size(); i++) {
                        Coordinate coord = line.getCoordinates().get(i);
                        info.append(String.format("%d. Широта: %.6f, Долгота: %.6f\n",
                                i+1, coord.getLatitude(), coord.getLongitude()));
                    }
                } else if (obj instanceof PolygonObject) {
                    PolygonObject polygon = (PolygonObject) obj;
                    info.append("\n=== КООРДИНАТЫ ВЕРШИН ===\n");
                    for (int i = 0; i < polygon.getCoordinates().size(); i++) {
                        Coordinate coord = polygon.getCoordinates().get(i);
                        info.append(String.format("%d. Широта: %.6f, Долгота: %.6f\n",
                                i+1, coord.getLatitude(), coord.getLongitude()));
                    }
                }

                infoTextArea.setText(info.toString());
                break;
            }
        }
    }

    // ========== ОСНОВНЫЕ ДЕЙСТВИЯ ==========
    @FXML
    private void changeLayer() {
        String selected = layerComboBox.getValue();
        if (selected != null) {
            geoService.setActiveLayer(selected);
            updateObjectList();
            statusLabel.setText("Активный слой: " + selected);
        }
    }

    @FXML
    private void performSearch() {
        String query = searchField.getText().trim();
        if (!query.isEmpty()) {
            List<GeoObject> results = geoService.searchByName(query);
            StringBuilder info = new StringBuilder("=== РЕЗУЛЬТАТЫ ПОИСКА ===\n\n");

            if (results.isEmpty()) {
                info.append("Объекты не найдены\n");
            } else {
                info.append("Найдено объектов: ").append(results.size()).append("\n\n");
                for (GeoObject obj : results) {
                    info.append("• ").append(obj.getName()).append(" [")
                            .append(obj.getType()).append("]\n");
                    info.append("  Слой: ").append(findLayerForObject(obj)).append("\n");
                    info.append("  ").append(obj.displayInfo()).append("\n\n");
                }
            }

            infoTextArea.setText(info.toString());
            statusLabel.setText("Найдено объектов: " + results.size());
        }
    }

    private String findLayerForObject(GeoObject obj) {
        for (Layer layer : geoService.getLayers()) {
            if (layer.getObjects().contains(obj)) {
                return layer.getName();
            }
        }
        return "Неизвестно";
    }

    @FXML
    private void clearSearch() {
        searchField.clear();
        infoTextArea.clear();
    }

    @FXML
    private void clearMap() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Очистка карты");
        alert.setHeaderText("Очистить все объекты?");
        alert.setContentText("Это действие нельзя отменить.");

        if (alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            geoService = new GeoService();
            selectedObject = null;
            currentDrawing.clear();
            offsetX = 400;
            offsetY = 300;
            scale = 10000;
            updateAll();
            drawAllObjects();
            statusLabel.setText("Карта очищена");
        }
    }

    @FXML
    private void deleteSelectedObject() {
        if (selectedObject != null) {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle("Удаление объекта");
            alert.setHeaderText("Удалить объект '" + selectedObject.getName() + "'?");
            alert.setContentText("Это действие нельзя отменить.");

            if (alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
                String objName = selectedObject.getName();
                geoService.removeGeoObject(selectedObject.getId());
                selectedObject = null;
                updateAll();
                drawAllObjects();
                statusLabel.setText("Удален объект: " + objName);
            }
        } else {
            statusLabel.setText("Выберите объект для удаления");
        }
    }


    // ========== РЕДАКТИРОВАНИЕ ОБЪЕКТА ==========
    @FXML
    private void editObject() {
        if (selectedObject != null) {
            // Создаем диалог редактирования
            Dialog<String> dialog = new Dialog<>();
            dialog.setTitle("Редактирование объекта");
            dialog.setHeaderText("Редактирование: " + selectedObject.getName());

            // Кнопки
            ButtonType saveButtonType = new ButtonType("Сохранить", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, ButtonType.CANCEL);

            // Поля для редактирования
            GridPane grid = new GridPane();
            grid.setHgap(10);
            grid.setVgap(10);
            grid.setPadding(new Insets(20, 150, 10, 10));

            TextField nameField = new TextField(selectedObject.getName());
            TextArea descArea = new TextArea(selectedObject.getDescription());
            descArea.setPrefRowCount(3);
            descArea.setWrapText(true);

            grid.add(new Label("Название:"), 0, 0);
            grid.add(nameField, 1, 0);
            grid.add(new Label("Описание:"), 0, 1);
            grid.add(descArea, 1, 1);

            dialog.getDialogPane().setContent(grid);

            // Преобразование результата
            dialog.setResultConverter(dialogButton -> {
                if (dialogButton == saveButtonType) {
                    return nameField.getText() + "|" + descArea.getText();
                }
                return null;
            });

            // Обработка результата
            Optional<String> result = dialog.showAndWait();
            result.ifPresent(data -> {
                String[] parts = data.split("\\|", 2);
                if (parts.length == 2) {
                    selectedObject.setName(parts[0]);
                    selectedObject.setDescription(parts[1]);
                    updateAll();
                    drawAllObjects();
                    statusLabel.setText("Объект обновлен: " + parts[0]);
                }
            });
        } else {
            statusLabel.setText("Выберите объект для редактирования");
        }
    }

    // ========== МАСШТАБИРОВАНИЕ ==========
    @FXML
    private void zoomIn() {
        scale *= 1.2;
        scale = Math.min(scale, 50000);
        drawAllObjects();
    }

    @FXML
    private void zoomOut() {
        scale /= 1.2;
        scale = Math.max(scale, 1000);
        drawAllObjects();
    }

    @FXML
    private void zoomFit() {
        // Находим границы всех объектов
        List<GeoObject> objects = geoService.getAllObjects();
        if (objects.isEmpty()) {
            offsetX = 400;
            offsetY = 300;
            scale = 10000;
        } else {
            double minLat = Double.MAX_VALUE;
            double maxLat = -Double.MAX_VALUE;
            double minLon = Double.MAX_VALUE;
            double maxLon = -Double.MAX_VALUE;

            for (GeoObject obj : objects) {
                List<Coordinate> coords = getCoordinatesFromObject(obj);
                for (Coordinate coord : coords) {
                    minLat = Math.min(minLat, coord.getLatitude());
                    maxLat = Math.max(maxLat, coord.getLatitude());
                    minLon = Math.min(minLon, coord.getLongitude());
                    maxLon = Math.max(maxLon, coord.getLongitude());
                }
            }

            // Вычисляем центр
            double centerLat = (minLat + maxLat) / 2;
            double centerLon = (minLon + maxLon) / 2;

            // Вычисляем масштаб
            double latRange = maxLat - minLat;
            double lonRange = maxLon - minLon;
            double maxRange = Math.max(latRange, lonRange);

            // Добавляем отступы
            maxRange *= 1.2;

            // Устанавливаем масштаб
            scale = Math.min(canvas.getHeight(), canvas.getWidth()) / (maxRange * 111000); // 1 градус ≈ 111 км
            scale = Math.max(1000, Math.min(50000, scale));

            // Устанавливаем центр
            offsetX = canvas.getWidth() / 2;
            offsetY = canvas.getHeight() / 2;
        }

        drawAllObjects();
    }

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

    @FXML
    private void saveProject() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Сохранить проект");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("GIS Project Files", "*.gisfile"));
        fileChooser.setInitialFileName("project.gisfile");

        File file = fileChooser.showSaveDialog(canvas.getScene().getWindow());
        if (file != null) {
            try {
                String filename = file.getAbsolutePath();
                if (!filename.endsWith(".gisfile")) {
                    filename += ".gisfile";
                }
                // Используем новый метод сохранения
                serializationService.saveProject(geoService, filename);
                statusLabel.setText("Проект сохранен: " + file.getName());
            } catch (IOException e) {
                statusLabel.setText("Ошибка сохранения: " + e.getMessage());
                showError("Ошибка сохранения", e.getMessage());
            }
        }
    }

    @FXML
    private void loadProject() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Открыть проект");
        fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("GIS Project Files", "*.gisfile"));

        File file = fileChooser.showOpenDialog(canvas.getScene().getWindow());
        if (file != null) {
            try {
                SerializationService.ProjectData project =
                        serializationService.loadProject(file.getAbsolutePath());
                geoService.restoreFromProject(project);
                updateAll();
                drawAllObjects();
                statusLabel.setText("Загружен проект: " + file.getName());
            } catch (Exception e) {
                statusLabel.setText("Ошибка загрузки: " + e.getMessage());
                showError("Ошибка загрузки", e.getMessage());
            }
        }
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}