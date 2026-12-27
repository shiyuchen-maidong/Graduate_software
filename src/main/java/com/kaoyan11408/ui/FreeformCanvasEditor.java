package com.kaoyan11408.ui;

import com.kaoyan11408.model.CanvasDocument;
import com.kaoyan11408.model.CanvasImageBlock;
import com.kaoyan11408.model.CanvasTextBlock;
import com.kaoyan11408.model.ImageAttachment;
import com.kaoyan11408.model.InkPoint;
import com.kaoyan11408.model.InkStroke;
import com.kaoyan11408.model.NewImage;
import com.kaoyan11408.service.NoteService;
import com.kaoyan11408.util.ImageSupport;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.stage.FileChooser;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 统一自由画布：文字块、图片和手写笔迹同时存在，可拖动、叠放、穿插。 */
public final class FreeformCanvasEditor extends VBox {
    public static final double PAGE_WIDTH = 600.0;
    public static final double PAGE_HEIGHT = 480.0;
    private static final int MAX_UNDO = 80;
    private static final Map<String, String> COLORS = new LinkedHashMap<>();
    private static final Map<String, Double> WIDTHS = new LinkedHashMap<>();

    static {
        COLORS.put("墨黑", "#2f2a20");
        COLORS.put("墨蓝", "#274b73");
        COLORS.put("暗红", "#8b3b32");
        COLORS.put("墨绿", "#2f654c");
        WIDTHS.put("细", 1.6);
        WIDTHS.put("中", 2.6);
        WIDTHS.put("粗", 4.2);
    }

    private final String idPrefix;
    private final Pane page = new Pane();
    private final Pane elementsLayer = new Pane();
    private final Canvas inkCanvas = new Canvas(PAGE_WIDTH, PAGE_HEIGHT);
    private final ScrollPane pageScroll = new ScrollPane(page);
    private final ToggleButton selectButton = new ToggleButton("选择");
    private final ToggleButton penButton = new ToggleButton("画笔");
    private final ToggleButton eraserButton = new ToggleButton("橡皮");
    private final Button addTextButton = new Button("添加文字");
    private final Button addImageButton = new Button("添加图片");
    private final Button pasteImageButton = new Button("粘贴图片");
    private final Button undoButton = new Button("撤销");
    private final Button redoButton = new Button("重做");
    private final Button clearInkButton = new Button("清空手写");
    private final ComboBox<String> colorBox = new ComboBox<>();
    private final ComboBox<String> widthBox = new ComboBox<>();
    private final Label status = new Label();
    private final Map<Long, TextBlockEntry> textEntries = new LinkedHashMap<>();
    private final Map<Long, ImageBlockEntry> imageEntries = new LinkedHashMap<>();
    private final List<ImageAttachment> attachments = new ArrayList<>();
    private final List<List<InkStroke>> undoStack = new ArrayList<>();
    private final List<List<InkStroke>> redoStack = new ArrayList<>();
    private List<InkStroke> strokes = new ArrayList<>();
    private InkStroke activeStroke;
    private boolean erasing;
    private boolean eraserChanged;
    private boolean loading;
    private long nextId = 1;
    private int nextZ = 1;
    private Runnable onChange = () -> {
    };

    public FreeformCanvasEditor(String idPrefix) {
        this.idPrefix = idPrefix;
        setSpacing(6.0);
        getStyleClass().add("freeform-editor");
        ToggleGroup tools = new ToggleGroup();
        selectButton.setToggleGroup(tools);
        penButton.setToggleGroup(tools);
        eraserButton.setToggleGroup(tools);
        selectButton.setSelected(true);
        toolbarButton(selectButton, idPrefix + "SelectToolButton", "freeform-tool-button");
        toolbarButton(penButton, idPrefix + "PenButton", "freeform-tool-button");
        toolbarButton(eraserButton, idPrefix + "EraserButton", "freeform-tool-button");
        secondary(addTextButton, idPrefix + "AddTextButton");
        secondary(addImageButton, idPrefix + "AddImageButton");
        secondary(pasteImageButton, idPrefix + "PasteImageButton");
        secondary(undoButton, idPrefix + "UndoButton");
        secondary(redoButton, idPrefix + "RedoButton");
        secondary(clearInkButton, idPrefix + "ClearInkButton");
        colorBox.setItems(FXCollections.observableArrayList(COLORS.keySet()));
        colorBox.setValue("墨黑");
        colorBox.setPrefWidth(78.0);
        widthBox.setItems(FXCollections.observableArrayList(WIDTHS.keySet()));
        widthBox.setValue("中");
        widthBox.setPrefWidth(64.0);
        colorBox.setId(idPrefix + "InkColorBox");
        widthBox.setId(idPrefix + "InkWidthBox");
        FlowPane toolbar = new FlowPane(6.0, 4.0, selectButton, penButton, eraserButton,
                addTextButton, addImageButton, pasteImageButton,
                undoButton, redoButton, clearInkButton, colorBox, widthBox);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.getStyleClass().add("freeform-toolbar");
        HBox.setHgrow(toolbar, Priority.ALWAYS);
        status.getStyleClass().add("status-label");
        status.setVisible(false);
        status.setManaged(false);
        status.setWrapText(true);

        selectButton.setOnAction(event -> updateToolMode());
        penButton.setOnAction(event -> updateToolMode());
        eraserButton.setOnAction(event -> updateToolMode());
        addTextButton.setOnAction(event -> addTextBlock());
        addImageButton.setOnAction(event -> chooseImages());
        pasteImageButton.setOnAction(event -> pasteImage());
        undoButton.setOnAction(event -> undo());
        redoButton.setOnAction(event -> redo());
        clearInkButton.setOnAction(event -> clearInkWithConfirm());

        elementsLayer.setPrefSize(PAGE_WIDTH, PAGE_HEIGHT);
        elementsLayer.setMinSize(PAGE_WIDTH, PAGE_HEIGHT);
        elementsLayer.setMaxSize(PAGE_WIDTH, PAGE_HEIGHT);
        page.setPrefSize(PAGE_WIDTH, PAGE_HEIGHT);
        page.setMinSize(PAGE_WIDTH, PAGE_HEIGHT);
        page.setMaxSize(PAGE_WIDTH, PAGE_HEIGHT);
        page.getStyleClass().add("freeform-page");
        inkCanvas.setId(idPrefix + "InkCanvas");
        inkCanvas.setCursor(Cursor.CROSSHAIR);
        inkCanvas.getStyleClass().add("freeform-ink-canvas");
        page.getChildren().addAll(elementsLayer, inkCanvas);
        pageScroll.setContent(page);
        pageScroll.setFitToWidth(false);
        pageScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        pageScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        pageScroll.getStyleClass().add("freeform-page-scroll");
        pageScroll.setPrefViewportHeight(PAGE_HEIGHT);
        pageScroll.setMinHeight(280.0);
        pageScroll.setPrefHeight(PAGE_HEIGHT + 12.0);
        VBox.setVgrow(pageScroll, Priority.ALWAYS);
        inkCanvas.setOnMousePressed(this::handlePressed);
        inkCanvas.setOnMouseDragged(this::handleDragged);
        inkCanvas.setOnMouseReleased(event -> {
            activeStroke = null;
            erasing = false;
        });
        getChildren().addAll(toolbar, status, pageScroll);
        setMaxWidth(Double.MAX_VALUE);
        updateToolMode();
        updateButtons();
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange == null ? () -> {
        } : onChange;
    }

    public List<ImageAttachment> attachments() {
        return List.copyOf(attachments);
    }

    public CanvasDocument document() {
        List<CanvasTextBlock> texts = textEntries.values().stream()
                .map(entry -> new CanvasTextBlock(entry.id, entry.x, entry.y,
                        entry.width, entry.height, entry.z, entry.area.getText()))
                .sorted(Comparator.comparingInt(CanvasTextBlock::z))
                .toList();
        List<CanvasImageBlock> images = imageEntries.values().stream()
                .map(entry -> new CanvasImageBlock(entry.id, entry.imageIndex,
                        entry.x, entry.y, entry.width, entry.height, entry.z))
                .sorted(Comparator.comparingInt(CanvasImageBlock::z))
                .toList();
        return new CanvasDocument(texts, images, List.copyOf(strokes));
    }

    public void setDocument(CanvasDocument document, List<ImageAttachment> items) {
        loading = true;
        elementsLayer.getChildren().clear();
        textEntries.clear();
        imageEntries.clear();
        attachments.clear();
        if (items != null) {
            attachments.addAll(items);
        }
        strokes = new ArrayList<>(document == null ? List.of() : document.strokes());
        undoStack.clear();
        redoStack.clear();
        activeStroke = null;
        long maxId = 0;
        int maxZ = 0;
        if (document != null) {
            for (CanvasTextBlock block : document.textBlocks()) {
                TextBlockEntry entry = new TextBlockEntry(block);
                textEntries.put(entry.id, entry);
                elementsLayer.getChildren().add(entry.node);
                maxId = Math.max(maxId, entry.id);
                maxZ = Math.max(maxZ, entry.z);
            }
            for (CanvasImageBlock block : document.imageBlocks()) {
                if (block.imageIndex() < 0 || block.imageIndex() >= attachments.size()) {
                    continue;
                }
                ImageBlockEntry entry = new ImageBlockEntry(block);
                imageEntries.put(entry.id, entry);
                elementsLayer.getChildren().add(entry.node);
                maxId = Math.max(maxId, entry.id);
                maxZ = Math.max(maxZ, entry.z);
            }
        }
        sortElementNodes();
        nextId = maxId + 1;
        nextZ = maxZ + 1;
        selectButton.setSelected(true);
        updateToolMode();
        clearStatus();
        redrawInk();
        updateButtons();
        loading = false;
    }

    private void toolbarButton(ToggleButton button, String id, String styleClass) {
        button.setId(id);
        button.setFocusTraversable(false);
        button.getStyleClass().add(styleClass);
    }

    private void secondary(Button button, String id) {
        button.setId(id);
        button.setFocusTraversable(false);
        button.getStyleClass().add("freeform-command-button");
    }

    private void updateToolMode() {
        if (!selectButton.isSelected() && !penButton.isSelected() && !eraserButton.isSelected()) {
            selectButton.setSelected(true);
        }
        boolean drawing = penButton.isSelected() || eraserButton.isSelected();
        inkCanvas.setMouseTransparent(!drawing);
    }

    private void addTextBlock() {
        int count = textEntries.size();
        double x = clamp(0.06 + (count % 5) * 0.05, 0.02, 0.58);
        double y = clamp(0.08 + (count % 4) * 0.06, 0.04, 0.65);
        CanvasTextBlock block = new CanvasTextBlock(nextId++, x, y, 0.43, 0.18, nextZ++, "");
        TextBlockEntry entry = new TextBlockEntry(block);
        textEntries.put(entry.id, entry);
        elementsLayer.getChildren().add(entry.node);
        clearStatus();
        selectButton.setSelected(true);
        updateToolMode();
        entry.area.requestFocus();
        notifyChanged();
    }

    private void addImageAttachment(ImageAttachment attachment) {
        attachments.add(attachment);
        int index = attachments.size() - 1;
        int count = imageEntries.size();
        double width = 0.30;
        double height = heightFor(attachment, width);
        double x = clamp(0.50 + (count % 2) * 0.18, 0.02, 0.69);
        double y = clamp(0.10 + (count / 2) * 0.26, 0.04, 0.72);
        CanvasImageBlock block = new CanvasImageBlock(nextId++, index, x, y,
                width, height, nextZ++);
        ImageBlockEntry entry = new ImageBlockEntry(block);
        imageEntries.put(entry.id, entry);
        elementsLayer.getChildren().add(entry.node);
    }

    private double heightFor(ImageAttachment attachment, double widthFraction) {
        double widthPx = widthFraction * PAGE_WIDTH;
        if (attachment.width() <= 0) {
            return 0.22;
        }
        double pxHeight = widthPx * attachment.height() / attachment.width();
        return clamp(pxHeight / PAGE_HEIGHT, 0.12, 0.5);
    }

    private void chooseImages() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("选择画布图片");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "图片文件", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));
        List<File> files = chooser.showOpenMultipleDialog(window());
        if (files == null) {
            return;
        }
        boolean changed = false;
        for (File file : files) {
            if (attachments.size() >= NoteService.MAX_IMAGES) {
                showError("每篇笔记最多添加 " + NoteService.MAX_IMAGES + " 张图片");
                break;
            }
            try {
                NewImage loaded = ImageSupport.loadFile(file.toPath());
                addImageAttachment(new ImageAttachment(null, loaded.originalName(),
                        loaded.mediaType(), loaded.data(), loaded.width(), loaded.height()));
                changed = true;
            } catch (IOException e) {
                showError(e.getMessage());
                break;
            }
        }
        if (changed) {
            clearStatus();
            notifyChanged();
        }
    }

    private void pasteImage() {
        if (attachments.size() >= NoteService.MAX_IMAGES) {
            showError("每篇笔记最多添加 " + NoteService.MAX_IMAGES + " 张图片");
            return;
        }
        try {
            Optional<NewImage> pasted = ImageSupport.fromClipboard(Clipboard.getSystemClipboard());
            if (pasted.isEmpty()) {
                showError("剪贴板中没有图片");
                return;
            }
            NewImage image = pasted.get();
            addImageAttachment(new ImageAttachment(null, image.originalName(),
                    image.mediaType(), image.data(), image.width(), image.height()));
            clearStatus();
            notifyChanged();
        } catch (IOException e) {
            showError(e.getMessage());
        }
    }

    private void removeImageBlock(ImageBlockEntry entry) {
        if (entry.imageIndex < 0 || entry.imageIndex >= attachments.size()) {
            return;
        }
        attachments.remove(entry.imageIndex);
        imageEntries.remove(entry.id);
        elementsLayer.getChildren().remove(entry.node);
        for (ImageBlockEntry other : imageEntries.values()) {
            if (other.imageIndex > entry.imageIndex) {
                other.imageIndex--;
            }
            if (other.imageIndex >= 0 && other.imageIndex < attachments.size()) {
                other.updateImage(attachments.get(other.imageIndex));
            }
        }
        notifyChanged();
    }

    private void bringToFront(long id) {
        if (loading) {
            return;
        }
        TextBlockEntry text = textEntries.get(id);
        if (text != null) {
            text.z = nextZ++;
            text.node.toFront();
            return;
        }
        ImageBlockEntry image = imageEntries.get(id);
        if (image != null) {
            image.z = nextZ++;
            image.node.toFront();
        }
    }

    private void sortElementNodes() {
        List<Node> nodes = new ArrayList<>();
        textEntries.values().forEach(entry -> nodes.add(entry.node));
        imageEntries.values().forEach(entry -> nodes.add(entry.node));
        nodes.sort(Comparator.comparingInt(node -> nodeZ(node)));
        elementsLayer.getChildren().setAll(nodes);
    }

    private int nodeZ(Node node) {
        for (TextBlockEntry entry : textEntries.values()) {
            if (entry.node == node) {
                return entry.z;
            }
        }
        for (ImageBlockEntry entry : imageEntries.values()) {
            if (entry.node == node) {
                return entry.z;
            }
        }
        return 0;
    }

    private void installDrag(Node target, Region node, long id, double[] offset,
                             java.util.function.DoubleConsumer onMove) {
        target.setOnMousePressed(event -> {
            if (event.getButton() != MouseButton.PRIMARY) {
                return;
            }
            bringToFront(id);
            onMove.accept(0.0);
            offset[0] = event.getSceneX() - node.getLayoutX();
            offset[1] = event.getSceneY() - node.getLayoutY();
            event.consume();
        });
        target.setOnMouseDragged(event -> {
            double maxX = Math.max(0.0, PAGE_WIDTH - node.getPrefWidth());
            double maxY = Math.max(0.0, PAGE_HEIGHT - node.getPrefHeight());
            double x = Math.max(0.0, Math.min(maxX, event.getSceneX() - offset[0]));
            double y = Math.max(0.0, Math.min(maxY, event.getSceneY() - offset[1]));
            node.setLayoutX(x);
            node.setLayoutY(y);
            onMove.accept(1.0);
            event.consume();
        });
    }

    private void handlePressed(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (!elementsLayer.getChildren().isEmpty() && !penButton.isSelected()
                && !eraserButton.isSelected()) {
            return;
        }
        if (eraserButton.isSelected()) {
            erasing = true;
            eraserChanged = false;
            eraseAt(event.getX(), event.getY());
        } else {
            pushUndo();
            InkPoint point = new InkPoint(event.getX() / PAGE_WIDTH,
                    event.getY() / PAGE_HEIGHT);
            activeStroke = new InkStroke(currentColor(), currentWidth(), List.of(point));
            strokes.add(activeStroke);
            redrawInk();
            notifyChanged();
        }
    }

    private void handleDragged(MouseEvent event) {
        if (erasing) {
            eraseAt(event.getX(), event.getY());
            return;
        }
        if (activeStroke == null) {
            return;
        }
        List<InkPoint> points = new ArrayList<>(activeStroke.points());
        points.add(new InkPoint(clamp(event.getX() / PAGE_WIDTH, 0.0, 1.0),
                clamp(event.getY() / PAGE_HEIGHT, 0.0, 1.0)));
        activeStroke = new InkStroke(activeStroke.color(), activeStroke.width(),
                List.copyOf(points));
        strokes.set(strokes.size() - 1, activeStroke);
        redrawInk();
    }

    private void eraseAt(double x, double y) {
        List<InkStroke> hits = strokes.stream()
                .filter(stroke -> strokeTouches(stroke, x, y))
                .toList();
        if (hits.isEmpty()) {
            return;
        }
        if (!eraserChanged) {
            pushUndo();
            eraserChanged = true;
        }
        strokes.removeIf(hits::contains);
        redrawInk();
        notifyChanged();
    }

    private boolean strokeTouches(InkStroke stroke, double x, double y) {
        List<InkPoint> points = stroke.points();
        if (points.isEmpty()) {
            return false;
        }
        double radius = 13.0;
        if (points.size() == 1) {
            return Math.hypot(pixelX(points.getFirst()) - x,
                    pixelY(points.getFirst()) - y) <= radius;
        }
        for (int i = 1; i < points.size(); i++) {
            InkPoint left = points.get(i - 1);
            InkPoint right = points.get(i);
            if (distanceToSegment(x, y, pixelX(left), pixelY(left),
                    pixelX(right), pixelY(right)) <= radius) {
                return true;
            }
        }
        return false;
    }

    private static double pixelX(InkPoint point) {
        return point.x() * PAGE_WIDTH;
    }

    private static double pixelY(InkPoint point) {
        return point.y() * PAGE_HEIGHT;
    }

    private void pushUndo() {
        undoStack.add(List.copyOf(strokes));
        if (undoStack.size() > MAX_UNDO) {
            undoStack.removeFirst();
        }
        redoStack.clear();
        updateButtons();
    }

    private void undo() {
        if (undoStack.isEmpty()) {
            return;
        }
        redoStack.add(List.copyOf(strokes));
        strokes = new ArrayList<>(undoStack.removeLast());
        activeStroke = null;
        redrawInk();
        notifyChanged();
    }

    private void redo() {
        if (redoStack.isEmpty()) {
            return;
        }
        undoStack.add(List.copyOf(strokes));
        strokes = new ArrayList<>(redoStack.removeLast());
        activeStroke = null;
        redrawInk();
        notifyChanged();
    }

    private void clearInkWithConfirm() {
        if (strokes.isEmpty()) {
            return;
        }
        boolean confirmed = ConfirmDialog.confirmDestructive(
                window(), stylesheets(), "清空手写",
                "清空当前画布上的手写笔迹？", "文字块和图片不会受影响，清空后仍可以撤销。");
        if (!confirmed) {
            return;
        }
        pushUndo();
        strokes.clear();
        activeStroke = null;
        redrawInk();
        notifyChanged();
    }

    private void redrawInk() {
        GraphicsContext gc = inkCanvas.getGraphicsContext2D();
        gc.clearRect(0.0, 0.0, PAGE_WIDTH, PAGE_HEIGHT);
        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setLineJoin(StrokeLineJoin.ROUND);
        for (InkStroke stroke : strokes) {
            drawStroke(gc, stroke);
        }
        updateButtons();
    }

    private void drawStroke(GraphicsContext gc, InkStroke stroke) {
        if (stroke.points().isEmpty()) {
            return;
        }
        try {
            gc.setStroke(Color.web(stroke.color()));
        } catch (IllegalArgumentException e) {
            gc.setStroke(Color.web("#2f2a20"));
        }
        gc.setLineWidth(Math.max(0.8, stroke.width()));
        gc.setFill(gc.getStroke());
        if (stroke.points().size() == 1) {
            InkPoint point = stroke.points().getFirst();
            double radius = gc.getLineWidth() / 2.0;
            gc.fillOval(pixelX(point) - radius, pixelY(point) - radius,
                    radius * 2.0, radius * 2.0);
            return;
        }
        for (int i = 1; i < stroke.points().size(); i++) {
            InkPoint left = stroke.points().get(i - 1);
            InkPoint right = stroke.points().get(i);
            gc.strokeLine(pixelX(left), pixelY(left), pixelX(right), pixelY(right));
        }
    }

    private String currentColor() {
        return COLORS.getOrDefault(colorBox.getValue(), COLORS.get("墨黑"));
    }

    private double currentWidth() {
        return WIDTHS.getOrDefault(widthBox.getValue(), WIDTHS.get("中"));
    }

    private void updateButtons() {
        undoButton.setDisable(undoStack.isEmpty());
        redoButton.setDisable(redoStack.isEmpty());
        clearInkButton.setDisable(strokes.isEmpty());
    }

    private void notifyChanged() {
        if (!loading) {
            onChange.run();
            updateButtons();
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double distanceToSegment(double px, double py,
                                            double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        if (dx == 0.0 && dy == 0.0) {
            return Math.hypot(px - x1, py - y1);
        }
        double t = ((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy);
        t = Math.max(0.0, Math.min(1.0, t));
        return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
    }

    private javafx.stage.Window window() {
        return getScene() == null ? null : getScene().getWindow();
    }

    private List<String> stylesheets() {
        return getScene() == null ? List.of() : List.copyOf(getScene().getStylesheets());
    }

    private void clearStatus() {
        status.setText("");
        status.setVisible(false);
        status.setManaged(false);
    }

    private void showError(String message) {
        status.setText(message == null ? "画布操作失败" : message);
        status.getStyleClass().removeAll("status-error", "status-ok");
        status.getStyleClass().add("status-error");
        status.setVisible(true);
        status.setManaged(true);
    }

    private final class TextBlockEntry {
        private final long id;
        private final TextArea area;
        private final StackPane node;
        private double x;
        private double y;
        private final double width;
        private final double height;
        private int z;

        private TextBlockEntry(CanvasTextBlock block) {
            id = block.id();
            x = block.x();
            y = block.y();
            width = block.width();
            height = block.height();
            z = block.z();
            area = new TextArea(block.text());
            area.setWrapText(true);
            area.getStyleClass().add("canvas-text-area");
            area.setMinHeight(0.0);
            area.setFocusTraversable(true);
            Label grip = new Label("⋮⋮");
            grip.getStyleClass().add("canvas-block-grip");
            grip.setCursor(Cursor.MOVE);
            Tooltip.install(grip, new Tooltip("拖动文字块"));
            Button delete = new Button("×");
            delete.getStyleClass().add("canvas-block-delete");
            delete.setFocusTraversable(false);
            HBox actions = new HBox(2.0, grip, delete);
            actions.setAlignment(Pos.CENTER_RIGHT);
            actions.getStyleClass().add("canvas-block-actions");
            actions.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            actions.setPickOnBounds(false);
            node = new StackPane(area, actions);
            StackPane.setAlignment(actions, Pos.TOP_RIGHT);
            StackPane.setMargin(actions, new Insets(2.0, 3.0, 2.0, 2.0));
            node.getStyleClass().add("canvas-text-block");
            double pixelWidth = width * PAGE_WIDTH;
            double pixelHeight = height * PAGE_HEIGHT;
            node.setPrefSize(pixelWidth, pixelHeight);
            node.setMinSize(pixelWidth, pixelHeight);
            node.setMaxSize(pixelWidth, pixelHeight);
            node.setLayoutX(x * PAGE_WIDTH);
            node.setLayoutY(y * PAGE_HEIGHT);
            area.textProperty().addListener((obs, oldValue, newValue) -> {
                if (!loading) {
                    notifyChanged();
                }
            });
            delete.setOnAction(event -> removeTextBlock(this));
            double[] offset = new double[2];
            installDrag(grip, node, id, offset, direction -> {
                if (direction > 0.0) {
                    x = node.getLayoutX() / PAGE_WIDTH;
                    y = node.getLayoutY() / PAGE_HEIGHT;
                    notifyChanged();
                }
            });
        }
    }

    private final class ImageBlockEntry {
        private final long id;
        private int imageIndex;
        private final ImageView view;
        private final StackPane node;
        private double x;
        private double y;
        private final double width;
        private final double height;
        private int z;

        private ImageBlockEntry(CanvasImageBlock block) {
            id = block.id();
            imageIndex = block.imageIndex();
            x = block.x();
            y = block.y();
            width = block.width();
            height = block.height();
            z = block.z();
            view = new ImageView();
            view.setPreserveRatio(true);
            view.setSmooth(true);
            view.setFitWidth(width * PAGE_WIDTH);
            view.setFitHeight(height * PAGE_HEIGHT);
            view.getStyleClass().add("canvas-image");
            Label grip = new Label("⋮⋮");
            grip.getStyleClass().add("canvas-block-grip");
            grip.setCursor(Cursor.MOVE);
            Tooltip.install(grip, new Tooltip("拖动图片"));
            Button delete = new Button("×");
            delete.getStyleClass().add("canvas-block-delete");
            delete.setFocusTraversable(false);
            HBox actions = new HBox(2.0, grip, delete);
            actions.setAlignment(Pos.CENTER_RIGHT);
            actions.getStyleClass().add("canvas-block-actions");
            actions.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            actions.setPickOnBounds(false);
            node = new StackPane(view, actions);
            StackPane.setAlignment(actions, Pos.TOP_RIGHT);
            StackPane.setMargin(actions, new Insets(2.0, 3.0, 2.0, 2.0));
            node.getStyleClass().add("canvas-image-block");
            double pixelWidth = width * PAGE_WIDTH;
            double pixelHeight = height * PAGE_HEIGHT;
            node.setPrefSize(pixelWidth, pixelHeight);
            node.setMinSize(pixelWidth, pixelHeight);
            node.setMaxSize(pixelWidth, pixelHeight);
            node.setLayoutX(x * PAGE_WIDTH);
            node.setLayoutY(y * PAGE_HEIGHT);
            delete.setOnAction(event -> removeImageBlock(this));
            updateImage(attachments.get(imageIndex));
            double[] offset = new double[2];
            installDrag(grip, node, id, offset, direction -> {
                if (direction > 0.0) {
                    x = node.getLayoutX() / PAGE_WIDTH;
                    y = node.getLayoutY() / PAGE_HEIGHT;
                    notifyChanged();
                }
            });
            installDrag(view, node, id, offset, direction -> {
                if (direction > 0.0) {
                    x = node.getLayoutX() / PAGE_WIDTH;
                    y = node.getLayoutY() / PAGE_HEIGHT;
                    notifyChanged();
                }
            });
        }

        private void updateImage(ImageAttachment attachment) {
            view.setImage(new Image(new ByteArrayInputStream(attachment.data())));
        }
    }

    private void removeTextBlock(TextBlockEntry entry) {
        textEntries.remove(entry.id);
        elementsLayer.getChildren().remove(entry.node);
        notifyChanged();
    }
}
