package com.citavex.bdd;

import io.cucumber.java.After;
import io.cucumber.java.es.Cuando;
import io.cucumber.java.es.Dado;
import io.cucumber.java.es.Entonces;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ListCell;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;

import static com.citavex.bdd.Pantalla.aviso;
import static com.citavex.bdd.Pantalla.boton;
import static com.citavex.bdd.Pantalla.botonDeAlerta;
import static com.citavex.bdd.Pantalla.botonQueEmpieza;
import static com.citavex.bdd.Pantalla.bloqueDe;
import static com.citavex.bdd.Pantalla.campoConPrompt;
import static com.citavex.bdd.Pantalla.campoDeFormulario;
import static com.citavex.bdd.Pantalla.chipExacto;
import static com.citavex.bdd.Pantalla.chipQueEmpieza;
import static com.citavex.bdd.Pantalla.clic;
import static com.citavex.bdd.Pantalla.dobleClic;
import static com.citavex.bdd.Pantalla.enLista;
import static com.citavex.bdd.Pantalla.esperar;
import static com.citavex.bdd.Pantalla.esperarHabilitado;
import static com.citavex.bdd.Pantalla.escribir;
import static com.citavex.bdd.Pantalla.etiqueta;
import static com.citavex.bdd.Pantalla.mensajeDeAlerta;
import static com.citavex.bdd.Pantalla.visible;

/**
 * Pasos en español. Cada frase del .feature describe lo que hace o ve una persona;
 * aquí se traduce a clics y lecturas de la ventana real.
 */
public class PasosCitavex {

    // ------------------------------------------------------------ antecedentes

    @Dado("un negocio de peluquería configurado con la clienta {string}")
    public void negocioConfigurado(String clienta) throws Exception {
        Entorno.negocioConfigurado("PELUQUERIA", clienta);
    }

    @Dado("un negocio nuevo que todavía no se ha configurado")
    public void negocioNuevo() throws Exception {
        Entorno.negocioNuevo();
    }

    @Dado("ya existe una cita de {string} mañana a las {string}")
    public void citaDeManana(String clienta, String hora) {
        Entorno.citaManana(clienta, hora);
    }

    // ----------------------------------------------------------------- acciones

    @Cuando("abro la agenda")
    public void abroAgenda() {
        clic("sección Agenda", boton("Agenda"));
    }

    @Cuando("voy al día siguiente en la agenda")
    public void diaSiguiente() {
        // Hasta el día de trabajo (mañana, o pasado si mañana cierra).
        long pasos = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), Entorno.diaDeTrabajo());
        for (long i = 0; i < pasos; i++) {
            clic("día siguiente", boton("›"));
        }
    }

    @Cuando("pulso Nueva cita")
    public void pulsoNuevaCita() {
        clic("botón Nueva cita", visible(n -> n instanceof Button b && b.getStyleClass().contains("boton-grande")));
    }

    @Cuando("elijo la clienta {string} y el servicio {string}")
    public void eligoClientaYServicio(String clienta, String servicio) {
        clic("clienta " + clienta, enLista(clienta));
        clic("servicio " + servicio, chipQueEmpieza(servicio));
    }

    @Cuando("elijo la hora {string}")
    public void eligoHora(String hora) {
        clic("hora libre " + hora, chipExacto(hora));
    }

    @Cuando("escribo la hora {string}")
    public void escriboHora(String hora) {
        escribir(campoConPrompt("HH:mm"), "campo de hora", hora);
    }

    @Cuando("confirmo la cita")
    public void confirmoCita() {
        esperarHabilitado("botón Agendar cita", boton("Agendar cita"));
        clic("botón Agendar cita", boton("Agendar cita"));
    }

    @Cuando("hago doble clic en la cita de {string}")
    public void dobleClicEnCita(String clienta) {
        dobleClic("cita de " + clienta, bloqueDe(clienta));
    }

    @Cuando("selecciono la cita de {string}")
    public void seleccionoCita(String clienta) {
        clic("cita de " + clienta, bloqueDe(clienta));
    }

    @Cuando("elijo la hora {string} en la reprogramación")
    public void eligoHoraReprogramacion(String hora) {
        eligoHora(hora);
    }

    @Cuando("guardo los cambios")
    public void guardoCambios() {
        clic("botón Guardar cambios", boton("Guardar cambios"));
    }

    @Cuando("cancelo la cita y confirmo")
    public void cancelarYConfirmar() {
        clic("botón Cancelar cita", boton("Cancelar cita"));
        esperar("pregunta de confirmación", mensajeDeAlerta("¿Cancelar la cita"));
        clic("confirmar cancelación", botonDeAlerta("Sí", "Yes"));
    }

    @Cuando("pulso la tecla {string}")
    public void pulsoTecla(String tecla) {
        Pantalla.pulsar(javafx.scene.input.KeyCode.valueOf(tecla));
    }

    @Entonces("veo el título {string}")
    public void veoTitulo(String titulo) {
        esperar("título «" + titulo + "»", etiqueta(titulo));
    }

    @Cuando("confirmo la cita seleccionada")
    public void confirmoSeleccionada() {
        esperarHabilitado("botón Confirmar", boton("Confirmar"));
        clic("botón Confirmar", boton("Confirmar"));
    }

    @Cuando("abro Clientes")
    public void abroClientes() {
        clic("sección Clientes", boton("Clientes"));
    }

    @Cuando("pulso Nuevo cliente")
    public void pulsoNuevoCliente() {
        clic("botón Nuevo cliente", boton("+ Nuevo cliente"));
    }

    @Cuando("escribo el nombre {string} y el teléfono {string}")
    public void escriboNombreYTelefono(String nombre, String telefono) {
        escribir(campoDeFormulario(0), "campo Nombre", nombre);
        escribir(campoDeFormulario(1), "campo Teléfono", telefono);
    }

    @Cuando("guardo la clienta")
    public void guardoClienta() {
        clic("botón Guardar de la ficha", boton("Guardar"));
    }

    @Cuando("busco {string} en Clientes")
    public void buscoEnClientes(String texto) {
        escribir(campoConPrompt("Buscar por nombre o teléfono…"), "buscador de clientes", texto);
    }

    @Cuando("elijo el tipo {string} y pulso Empezar")
    public void elijoTipoYEmpiezo(String tipo) {
        clic("tipo de negocio " + tipo, botonQueEmpieza(tipo));
        clic("botón Empezar", boton("Empezar"));
    }

    // ------------------------------------------------------------ comprobaciones

    @Entonces("veo el aviso {string}")
    public void veoAviso(String texto) {
        esperar("aviso «" + texto + "»", aviso(texto));
    }

    @Entonces("veo el aviso de horario ocupado")
    public void veoHorarioOcupado() {
        esperar("aviso de solape", mensajeDeAlerta("se solapa"));
        clic("aceptar el aviso", botonDeAlerta("OK", "Aceptar"));
    }

    @Entonces("veo el mensaje de nombre obligatorio")
    public void veoNombreObligatorio() {
        esperar("aviso de nombre obligatorio", mensajeDeAlerta("El nombre del cliente es obligatorio"));
        clic("aceptar el aviso", botonDeAlerta("OK", "Aceptar"));
    }

    @Cuando("reinicio la aplicación")
    public void reinicioAplicacion() throws Exception {
        Entorno.reiniciar();
    }

    @Entonces("no aparece el asistente de bienvenida")
    public void noApareceAsistente() {
        // Esperamos un margen generoso: si el asistente volviera a salir, aparecería enseguida.
        Pantalla.comprobarQueNoAparece("asistente de bienvenida", etiqueta("Bienvenido a Citavex"), 5_000);
    }

    @Entonces("veo el asistente de bienvenida")
    public void veoAsistente() {
        esperar("asistente de bienvenida", etiqueta("Bienvenido a Citavex"));
    }

    @Entonces("la agenda muestra la cita de {string} a las {string}")
    public void agendaMuestraCita(String clienta, String hora) {
        esperar("cita de " + clienta + " a las " + hora,
                visible(n -> n.getStyleClass().contains("bloque")
                        && Pantalla.contieneTexto(n, clienta) && Pantalla.contieneTexto(n, hora)));
    }

    @Entonces("la lista de clientes muestra a {string}")
    public void listaMuestraCliente(String clienta) {
        esperar("clienta " + clienta + " en la lista",
                visible(n -> n instanceof Labeled l && clienta.equals(l.getText())
                        && Pantalla.tieneAncestro(n, ListCell.class)));
    }

    // --------------------------------------------------------------- limpieza

    @After
    public void apagar() throws Exception {
        Entorno.apagar();
    }
}
