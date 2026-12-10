package com.citavex.ui;

import com.citavex.service.CatalogoService;
import com.citavex.service.CitaService;
import com.citavex.service.CopiasSeguridad;

/** Servicios de negocio que las vistas necesitan. Se crea una vez en {@code CitavexApp}. */
public record Contexto(CitaService citas, CatalogoService catalogo, CopiasSeguridad copias) {
}
