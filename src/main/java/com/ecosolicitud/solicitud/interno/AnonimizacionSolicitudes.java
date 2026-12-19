package com.ecosolicitud.solicitud.interno;

import com.ecosolicitud.cuenta.CuentaEliminada;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// Al dar de baja una cuenta, sus solicitudes pierden nombre, teléfono y
// dirección exacta. Corre dentro de la misma transacción que la baja.
@Component
class AnonimizacionSolicitudes {

    static final String NOMBRE_ANONIMO = "Anónimo";

    private final SolicitudRepository solicitudes;
    private final CiudadanoRepository ciudadanos;

    AnonimizacionSolicitudes(SolicitudRepository solicitudes, CiudadanoRepository ciudadanos) {
        this.solicitudes = solicitudes;
        this.ciudadanos = ciudadanos;
    }

    @EventListener
    void alEliminarCuenta(CuentaEliminada evento) {
        ciudadanos.findById(evento.usuarioId())
                .ifPresent(c -> c.renombrar(NOMBRE_ANONIMO));
        solicitudes.findByCiudadano_Id(evento.usuarioId())
                .forEach(Solicitud::anonimizar);
    }
}
