package com.kaoyan11408.ui;

import com.kaoyan11408.model.QuestionImage;
import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

/** 图片查看窗口：可单张逐页查看，也可把同一组图片并排显示。 */
public final class ImageViewer {
    private static final double MIN_ZOOM = 0.02;
    private static final double MAX_ZOOM = 8.0;
    private static final double IMAGE_GAP = 18.0;
    private static final double CANVAS_PADDING = 32.0;

    private ImageViewer() {
    }

    public static void show(Window owner, QuestionImage image, List<String> stylesheets) {
        showAll(owner, List.of(image), 0, stylesheets);
    }

    public static void showAll(Window owner, List<QuestionImage> images, List<String> stylesheets) {
        showAll(owner, images, 0, stylesheets);
    }

    /** 打开图片组；默认单张显示所点击的图片，可在工具栏切换为并排查看全部。 */
    public static void showAll(Window owner, List<QuestionImage> images, int initialIndex,
                               List<String> stylesheets) {
        if (images == null || images.isEmpty()) {
            return;
        }
        List<QuestionImage> stored = new ArrayList<>();
        List<Image> decoded = new ArrayList<>();
        for (QuestionImage candidate : images) {
            Image fxImage = new Image(new ByteArrayInputStream(candidate.data()));
            if (!fxImage.isError() && fxImage.getWidth() > 0 && fxImage.getHeight() > 0) {
                stored.add(candidate);
                decoded.add(fxImage);
            }
        }
        if (stored.isEmpty()) {
            return;
        }

        Stage stage = new Stage();
        stage.initModality(Modality.NONE);
        String title = "查看图片";
        if (stored.size() == 1 && !stored.getFirst().originalName().isBlank()) {
            title += " · " + stored.getFirst().originalName();
        } else if (stored.size() > 1) {
            title += " · 共 " + stored.size() + " 张";
        }
        stage.setTitle(title);

        final int[] currentIndex = {
                Math.max(0, Math.min(initialIndex, stored.size() - 1))
        };
        boolean[] sideBySide = {false};
        double[] dragOrder = {0.0};
        HBox gallery = new HBox(IMAGE_GAP);
        gallery.setAlignment(Pos.TOP_LEFT);
        gallery.getStyleClass().add("viewer-gallery");
        List<ImageView> views = new ArrayList<>();
        for (Image fxImage : decoded) {
            ImageView view = new ImageView(fxImage);
            view.setPreserveRatio(true);
            view.setSmooth(true);
            view.getStyleClass().add("viewer-image");
            double[] pressScene = new double[2];
            double[] startTranslate = new double[2];
            boolean[] dragging = {false};
            view.setOnMousePressed(event -> {
                if (!sideBySide[0] || event.getButton() != MouseButton.PRIMARY) {
                    return;
                }
                pressScene[0] = event.getSceneX();
                pressScene[1] = event.getSceneY();
                startTranslate[0] = view.getTranslateX();
                startTranslate[1] = view.getTranslateY();
                dragging[0] = true;
                view.setViewOrder(--dragOrder[0]);
                event.consume();
            });
            view.setOnMouseDragged(event -> {
                if (!dragging[0]) {
                    return;
                }
                view.setTranslateX(startTranslate[0] + event.getSceneX() - pressScene[0]);
                view.setTranslateY(startTranslate[1] + event.getSceneY() - pressScene[1]);
                event.consume();
            });
            view.setOnMouseReleased(event -> {
                if (!dragging[0]) {
                    return;
                }
                dragging[0] = false;
                event.consume();
            });
            views.add(view);
            gallery.getChildren().add(view);
        }

        Group group = new Group(gallery);
        StackPane holder = new StackPane(group);
        holder.setAlignment(Pos.CENTER);
        holder.getStyleClass().add("viewer-canvas");
        ScrollPane scroll = new ScrollPane(holder);
        scroll.setPannable(true);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.getStyleClass().add("viewer-scroll");

        Label zoomLabel = new Label("100%");
        zoomLabel.setId("zoomLabel");
        zoomLabel.getStyleClass().add("viewer-zoom");
        SimpleDoubleProperty zoom = new SimpleDoubleProperty(1.0);
        Runnable updateZoom = () -> {
            double scale = zoom.get();
            for (int i = 0; i < views.size(); i++) {
                Image fxImage = decoded.get(i);
                ImageView view = views.get(i);
                view.setFitWidth(Math.max(1.0, fxImage.getWidth() * scale));
                view.setFitHeight(0.0);
            }
            zoomLabel.setText(Math.round(scale * 100) + "%");
            gallery.requestLayout();
            group.requestLayout();
            holder.requestLayout();
        };
        java.util.function.DoubleUnaryOperator clamp =
                value -> Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, value));
        Runnable fit = () -> {
            double viewportWidth = scroll.getViewportBounds().getWidth() - CANVAS_PADDING;
            double viewportHeight = scroll.getViewportBounds().getHeight() - CANVAS_PADDING;
            if (viewportWidth <= 0 || viewportHeight <= 0) {
                viewportWidth = stage.getWidth() - CANVAS_PADDING - 24;
                viewportHeight = stage.getHeight() - CANVAS_PADDING - 100;
            }
            double totalWidth;
            double maxHeight;
            if (sideBySide[0]) {
                totalWidth = 0.0;
                maxHeight = 0.0;
                for (Image fxImage : decoded) {
                    totalWidth += fxImage.getWidth();
                    maxHeight = Math.max(maxHeight, fxImage.getHeight());
                }
                totalWidth += IMAGE_GAP * Math.max(0, decoded.size() - 1);
            } else {
                Image active = decoded.get(currentIndex[0]);
                totalWidth = active.getWidth();
                maxHeight = active.getHeight();
            }
            double scale = Math.min(viewportWidth / totalWidth, viewportHeight / maxHeight);
            zoom.set(clamp.applyAsDouble(scale));
            updateZoom.run();
        };
        java.util.function.DoubleConsumer zoomBy = factor -> {
            zoom.set(clamp.applyAsDouble(zoom.get() * factor));
            updateZoom.run();
        };

        Button previousImage = new Button("‹");
        previousImage.setId("prevImageButton");
        previousImage.getStyleClass().add("viewer-button");
        Label indexLabel = new Label();
        indexLabel.setId("imageIndexLabel");
        indexLabel.getStyleClass().add("viewer-zoom");
        Button nextImage = new Button("›");
        nextImage.setId("nextImageButton");
        nextImage.getStyleClass().add("viewer-button");

        Button zoomOut = new Button("−");
        zoomOut.setId("zoomOutButton");
        zoomOut.getStyleClass().add("viewer-button");
        zoomOut.setOnAction(event -> zoomBy.accept(1 / 1.25));
        Button zoomIn = new Button("+");
        zoomIn.setId("zoomInButton");
        zoomIn.getStyleClass().add("viewer-button");
        zoomIn.setOnAction(event -> zoomBy.accept(1.25));
        Button fitButton = new Button("适应窗口");
        fitButton.setId("fitButton");
        fitButton.getStyleClass().add("viewer-button");
        fitButton.setOnAction(event -> fit.run());
        Button actualButton = new Button("1:1");
        actualButton.setId("actualButton");
        actualButton.getStyleClass().add("viewer-button");
        actualButton.setOnAction(event -> {
            zoom.set(1.0);
            updateZoom.run();
        });
        Button modeButton = new Button();
        modeButton.setId("viewModeButton");
        modeButton.getStyleClass().add("viewer-button");
        Button closeButton = new Button("关闭");
        closeButton.setId("viewerCloseButton");
        closeButton.getStyleClass().add("viewer-button");
        closeButton.setOnAction(event -> stage.close());

        Runnable applyMode = () -> {
            boolean multiple = views.size() > 1;
            for (int i = 0; i < views.size(); i++) {
                boolean visible = sideBySide[0] || i == currentIndex[0];
                views.get(i).setVisible(visible);
                views.get(i).setManaged(visible);
                views.get(i).setCursor(sideBySide[0] ? Cursor.MOVE : Cursor.DEFAULT);
            }
            indexLabel.setText((currentIndex[0] + 1) + " / " + views.size());
            boolean singleMultiple = multiple && !sideBySide[0];
            previousImage.setVisible(singleMultiple);
            previousImage.setManaged(singleMultiple);
            nextImage.setVisible(singleMultiple);
            nextImage.setManaged(singleMultiple);
            indexLabel.setVisible(singleMultiple);
            indexLabel.setManaged(singleMultiple);
            modeButton.setVisible(multiple);
            modeButton.setManaged(multiple);
            modeButton.setText(sideBySide[0] ? "单张查看" : "并排查看全部");
            updateZoom.run();
            gallery.requestLayout();
            holder.requestLayout();
        };
        previousImage.setOnAction(event -> {
            currentIndex[0] = (currentIndex[0] - 1 + views.size()) % views.size();
            applyMode.run();
            Platform.runLater(fit);
        });
        nextImage.setOnAction(event -> {
            currentIndex[0] = (currentIndex[0] + 1) % views.size();
            applyMode.run();
            Platform.runLater(fit);
        });
        modeButton.setOnAction(event -> {
            sideBySide[0] = !sideBySide[0];
            applyMode.run();
            Platform.runLater(fit);
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);
        HBox toolbar = new HBox(8, previousImage, indexLabel, nextImage,
                zoomOut, zoomLabel, zoomIn, fitButton, actualButton, modeButton, spacer, closeButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.getStyleClass().add("viewer-toolbar");
        BorderPane root = new BorderPane(scroll, toolbar, null, null, null);
        root.getStyleClass().add("viewer-root");

        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        if (owner != null) {
            List<Screen> screens = Screen.getScreensForRectangle(
                    owner.getX(), owner.getY(), owner.getWidth(), owner.getHeight());
            if (!screens.isEmpty()) {
                screen = screens.getFirst().getVisualBounds();
            }
        }
        double width = Math.min(1280, Math.max(760, screen.getWidth() * 0.84));
        double height = Math.min(900, Math.max(560, screen.getHeight() * 0.84));
        Scene scene = new Scene(root, width, height);
        if (stylesheets != null) {
            scene.getStylesheets().addAll(stylesheets);
        }
        stage.setScene(scene);
        stage.setX(screen.getMinX() + (screen.getWidth() - width) / 2);
        stage.setY(screen.getMinY() + (screen.getHeight() - height) / 2);
        scroll.setOnScroll(event -> {
            if (event.getDeltaY() != 0) {
                zoomBy.accept(event.getDeltaY() > 0 ? 1.12 : 1 / 1.12);
                event.consume();
            }
        });
        for (ImageView view : views) {
            view.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2) {
                    fit.run();
                }
            });
        }
        scene.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                stage.close();
            } else if (event.getCode() == KeyCode.PLUS || event.getCode() == KeyCode.ADD
                    || event.getCode() == KeyCode.EQUALS) {
                zoomBy.accept(1.25);
            } else if (event.getCode() == KeyCode.MINUS || event.getCode() == KeyCode.SUBTRACT) {
                zoomBy.accept(1 / 1.25);
            }
        });
        stage.setOnShown(event -> Platform.runLater(fit));
        applyMode.run();
        stage.show();
        updateZoom.run();
    }
}
