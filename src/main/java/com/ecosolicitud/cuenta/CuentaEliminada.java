package com.ecosolicitud.cuenta;

// Se publica al dar de baja una cuenta (voluntaria o por inactividad).
// Quien tenga datos del vecino (solicitudes) escucha este evento y los
// anonimiza en la misma transacción.
public record CuentaEliminada(String usuarioId) {
}
