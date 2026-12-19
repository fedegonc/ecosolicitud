package com.ecosolicitud.cuenta.interno;

import java.time.Instant;
import java.time.ZoneOffset;

import com.ecosolicitud.cuenta.Cuentas;
import com.ecosolicitud.shared.Rol;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// Baja automática de ciudadanos sin uso. Solo cuentas de vecinos: los
// centros y la administración no entran. El plazo arranca en el despliegue
// para las cuentas que todavía no tienen fecha de último acceso.
@Component
class BajaInactivos {

    private final UsuariosRepository usuarios;
    private final Cuentas cuentas;
    private final int meses;

    BajaInactivos(UsuariosRepository usuarios, Cuentas cuentas,
            @Value("${ecosolicitud.privacidad.inactividad-meses:6}") int meses) {
        this.usuarios = usuarios;
        this.cuentas = cuentas;
        this.meses = meses;
    }

    // al arrancar: sin fecha = el plazo empieza ahora (fecha del despliegue)
    @EventListener(ApplicationReadyEvent.class)
    void alArrancar() {
        sellarSinFecha(Instant.now());
    }

    // una vez por día, a las 04:30
    @Scheduled(cron = "0 30 4 * * *")
    void barrer() {
        barrer(Instant.now());
    }

    @Transactional
    void sellarSinFecha(Instant ahora) {
        usuarios.findByRolAndActivoTrueAndUltimoAccesoIsNull(Rol.CIUDADANO).forEach(u -> {
            u.registrarAcceso(ahora);
            usuarios.save(u);
        });
    }

    // devuelve cuántas cuentas dio de baja
    int barrer(Instant ahora) {
        Instant corte = ahora.atZone(ZoneOffset.UTC).minusMonths(meses).toInstant();
        var inactivas = usuarios.findByRolAndActivoTrueAndUltimoAccesoBefore(Rol.CIUDADANO, corte);
        inactivas.forEach(u -> cuentas.eliminar(u.getId()));
        return inactivas.size();
    }
}
