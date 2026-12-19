package com.ecosolicitud.cuenta.interno;

import java.time.Instant;

import com.ecosolicitud.shared.Limites;
import com.ecosolicitud.shared.Rol;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "usuarios")
@Getter
public class UsuarioEntidad {

    @Id
    @Column(length = 64)
    private String id;
    @Column(nullable = false, unique = true, length = 20)
    private String telefono;
    @Column(nullable = false, length = 60)
    private String claveHash;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Rol rol;
    private String organizacionId;
    @Column(nullable = false, unique = true, length = Limites.NOMBRE)
    private String nombre;

    // opcional: solo quien lo carga puede recuperar la clave por correo
    @Column(unique = true, length = Limites.EMAIL)
    private String email;

    // default sí: las cuentas existentes quedan activas; una baja no entra
    // más pero conserva su historial de solicitudes
    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean activo = true;

    // prueba del consentimiento del aviso de privacidad al registrarse
    // (null en cuentas anteriores a este aviso)
    private Instant privacidadAceptadaEn;

    // último inicio de sesión: base de la baja por inactividad (null en
    // cuentas anteriores a este campo; la tarea les pone fecha al primer barrido)
    private Instant ultimoAcceso;

    protected UsuarioEntidad() {
    }

    public UsuarioEntidad(String id, String telefono, String claveHash, Rol rol,
            String organizacionId, String nombre) {
        this.id = id;
        this.telefono = telefono;
        this.claveHash = claveHash;
        this.rol = rol;
        this.organizacionId = organizacionId;
        this.nombre = nombre;
    }

    public void renovarClaveHash(String claveHash) {
        this.claveHash = claveHash;
    }

    public void cambiarDatos(String nombre, String telefono, String email) {
        this.nombre = nombre;
        this.telefono = telefono;
        this.email = email;
    }

    public void cambiarEmail(String email) {
        this.email = email;
    }

    public void cambiarActivo(boolean activo) {
        this.activo = activo;
    }

    public void aceptarPrivacidad(Instant cuando) {
        this.privacidadAceptadaEn = cuando;
    }

    public void registrarAcceso(Instant cuando) {
        this.ultimoAcceso = cuando;
    }

    // Baja: quita los datos personales y deja la cuenta inactiva. Teléfono y
    // nombre son únicos y no admiten nulo, así que van con una marca aleatoria
    // que no coincide con ningún dato real. La clave queda vacía: no hay forma
    // de entrar.
    public void anonimizar() {
        String marca = java.util.UUID.randomUUID().toString().replace("-", "")
                .substring(0, 12);
        this.telefono = "anon" + marca;
        this.nombre = "anon" + marca;
        this.email = null;
        this.claveHash = "";
        this.activo = false;
    }
}
