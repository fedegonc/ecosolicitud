package com.ecosolicitud.cuenta.interno;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.ecosolicitud.shared.Rol;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuariosRepository extends JpaRepository<UsuarioEntidad, String> {

    Optional<UsuarioEntidad> findByTelefono(String telefono);

    Optional<UsuarioEntidad> findByNombre(String nombre);

    Optional<UsuarioEntidad> findByEmail(String email);

    List<UsuarioEntidad> findByRolAndActivoTrueAndUltimoAccesoIsNull(Rol rol);

    List<UsuarioEntidad> findByRolAndActivoTrueAndUltimoAccesoBefore(Rol rol, Instant antes);
}
