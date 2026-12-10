package com.citavex;

import com.citavex.config.DatabaseConfig;
import com.citavex.config.UbicacionBase;
import com.citavex.repository.Repositorios;
import com.citavex.service.CatalogoService;
import com.citavex.service.CitaService;
import com.citavex.service.CopiasSeguridad;
import com.citavex.ui.Contexto;
import com.citavex.ui.Tareas;
import com.citavex.ui.MainController;
import com.zaxxer.hikari.HikariDataSource;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.time.Clock;
import java.nio.file.Path;
import java.util.Objects;

/** Aplicación JavaFX: abre la base de datos, arma los servicios y muestra la ventana principal. */
public class CitavexApp extends Application {

    /** Medida fija de la ventana: cabe en un portátil de 1366×768 con la barra de tareas visible. */
    static final double ANCHO_VENTANA = 1200;
    static final double ALTO_VENTANA = 680;

    private HikariDataSource dataSource;

    @Override
    public void start(Stage stage) throws Exception {
        Tareas.activar();
        Path archivo = DatabaseConfig.rutaPorDefecto();
        dataSource = DatabaseConfig.crearDataSource(new UbicacionBase(archivo).actual());
        Repositorios repos = Repositorios.crear(dataSource);
        Contexto ctx = new Contexto(
                new CitaService(repos, Clock.systemDefaultZone()),
                new CatalogoService(repos),
                new CopiasSeguridad(dataSource, archivo));

        FXMLLoader loader = new FXMLLoader(
                Objects.requireNonNull(getClass().getResource("/fxml/main.fxml"), "Falta main.fxml"));
        Parent raiz = loader.load();
        ((MainController) loader.getController()).inicializar(ctx);

        // Tamaño fijo: la interfaz está diseñada para esta medida y no se puede redimensionar.
        Scene escena = new Scene(raiz, ANCHO_VENTANA, ALTO_VENTANA);
        escena.getStylesheets().add(
                Objects.requireNonNull(getClass().getResource("/css/citavex.css"), "Falta citavex.css")
                        .toExternalForm());

        stage.setTitle("Citavex");
        stage.setResizable(false);
        stage.setScene(escena);
        stage.show();
    }

    @Override
    public void stop() {
        Tareas.desactivar();
        if (dataSource != null) {
            dataSource.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
