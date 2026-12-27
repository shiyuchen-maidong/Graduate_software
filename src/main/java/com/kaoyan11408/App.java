package com.kaoyan11408;

import atlantafx.base.theme.PrimerLight;
import com.kaoyan11408.db.Database;
import com.kaoyan11408.ui.MainController;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class App extends Application {
    private AppContext context;
    private Logger logger;

    @Override
    public void init() {
        logger = LoggerFactory.getLogger(App.class);
        Database.defaultPath();
        context = AppContext.create(Database.defaultPath());
        logger.info("应用启动，数据库：{}", context.database().path());
    }

    @Override
    public void start(Stage stage) throws Exception {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        FXMLLoader loader = new FXMLLoader(App.class.getResource("/fxml/MainView.fxml"));
        loader.setController(new MainController(context));
        Parent root = loader.load();
        Scene scene = new Scene(root, 1460, 900);
        scene.getStylesheets().add(App.class.getResource("/css/app.css").toExternalForm());
        scene.setFill(Color.web("#f4efe3"));
        if (stage.getStyle() != StageStyle.UNDECORATED) {
            stage.initStyle(StageStyle.UNDECORATED);
        }
        stage.setTitle("考研 11408 备考");
        stage.setMinWidth(1240);
        stage.setMinHeight(780);
        stage.setScene(scene);
        stage.show();
    }

    @Override
    public void stop() {
        if (context != null) {
            context.close();
        }
        if (logger != null) {
            logger.info("应用退出");
        }
    }
}
