package com.ecosolicitud.cuenta.interno;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import com.ecosolicitud.shared.Rol;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Epic("Protección de datos")
@Feature("Baja automática por inactividad")
class BajaInactivosTest {

    private static final Instant AHORA = Instant.now();

    @Autowired
    private BajaInactivos bajas;
    @Autowired
    private UsuariosRepository usuarios;

    @Test
    @DisplayName("La tarea da de baja al ciudadano inactivo y no toca activos ni centros")
    void tareaDaDeBajaSoloAlCiudadanoInactivo() {
        var inactivo = guardar(Rol.CIUDADANO, AHORA.minus(Duration.ofDays(200)));
        var activo = guardar(Rol.CIUDADANO, AHORA.minus(Duration.ofDays(10)));
        var centro = guardar(Rol.ORGANIZACION, AHORA.minus(Duration.ofDays(400)));

        bajas.barrer(AHORA);

        var dadoDeBaja = usuarios.findById(inactivo.getId()).orElseThrow();
        assertThat(dadoDeBaja.isActivo()).isFalse();
        assertThat(dadoDeBaja.getNombre()).startsWith("anon");
        assertThat(usuarios.findById(activo.getId()).orElseThrow().isActivo()).isTrue();
        assertThat(usuarios.findById(centro.getId()).orElseThrow().isActivo()).isTrue();
    }

    @Test
    @DisplayName("Una cuenta sin fecha de último acceso recibe fecha y no se borra de golpe")
    void cuentaSinFechaArrancaElPlazo() {
        var sinFecha = guardar(Rol.CIUDADANO, null);

        bajas.sellarSinFecha(AHORA);
        assertThat(usuarios.findById(sinFecha.getId()).orElseThrow().getUltimoAcceso())
                .isNotNull();

        bajas.barrer(AHORA);
        assertThat(usuarios.findById(sinFecha.getId()).orElseThrow().isActivo()).isTrue();
    }

    private UsuarioEntidad guardar(Rol rol, Instant ultimoAcceso) {
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        String telefono = "598" + String.format("%09d",
                ThreadLocalRandom.current().nextLong(0, 1_000_000_000L));
        var entidad = new UsuarioEntidad(UUID.randomUUID().toString(), telefono, "hash-de-prueba",
                rol, rol == Rol.ORGANIZACION ? "frontera-limpia" : null, "baja" + sufijo);
        if (ultimoAcceso != null) {
            entidad.registrarAcceso(ultimoAcceso);
        }
        return usuarios.save(entidad);
    }
}
