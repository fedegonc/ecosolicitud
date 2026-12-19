package com.ecosolicitud.solicitud.interno;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.ecosolicitud.shared.Limites;
import com.ecosolicitud.shared.Material;
import com.ecosolicitud.shared.Ubicacion;
import com.ecosolicitud.solicitud.Estado;
import com.ecosolicitud.solicitud.SolicitudMedicion;
import com.ecosolicitud.solicitud.SolicitudSemilla;
import com.ecosolicitud.solicitud.TransicionInvalidaException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "solicitudes", indexes = {
        @Index(name = "ix_sol_ciudadano", columnList = "ciudadano_id, creada_en"),
        @Index(name = "ix_sol_org", columnList = "organizacion_id, estado"),
        // estadísticas: solicitudes creadas desde una fecha, de todos los centros
        @Index(name = "ix_sol_creada", columnList = "creada_en")})
@Getter
public class Solicitud implements SolicitudMedicion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "ciudadano_id")
    private Ciudadano ciudadano;
    @NotBlank
    @Size(max = Limites.DIRECCION)
    @Column(nullable = false, length = Limites.DIRECCION)
    private String direccion;
    @Size(max = Limites.REFERENCIA)
    @Column(length = Limites.REFERENCIA)
    private String referencia;
    // ambas null o ambas presentes: marcar el mapa es opcional
    private Double latitud;
    private Double longitud;
    @NotEmpty
    @BatchSize(size = 50)
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "solicitud_materiales",
            joinColumns = @JoinColumn(name = "solicitud_id"),
            inverseJoinColumns = @JoinColumn(name = "material_id"))
    @OrderColumn(name = "orden")
    private List<Material> materiales = new ArrayList<>();
    private String organizacionId;
    @NotBlank
    @Size(max = Limites.CONTACTO)
    @Column(nullable = false, length = Limites.CONTACTO)
    private String contacto;
    @Size(max = Limites.NOTA)
    @Column(length = Limites.NOTA)
    private String nota;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    private Instant creadaEn;
    private Instant respondidaEn;
    // se fija al aceptar y no se borra: una aceptada que después se rechaza sigue contando
    private Instant aceptadaEn;
    private Instant finalizadaEn;
    // prueba del consentimiento del aviso de privacidad al enviar (null en datos semilla)
    private Instant consentimientoEn;
    @Version
    private long version;

    protected Solicitud() {
    }

    public static Solicitud nueva(String direccion, String referencia, Ubicacion ubicacion,
            List<Material> materiales, String organizacionId, String nota, String contacto,
            Ciudadano ciudadano) {
        var sol = new Solicitud();
        sol.ciudadano = ciudadano;
        sol.direccion = direccion;
        sol.referencia = referencia;
        sol.ponerUbicacion(ubicacion);
        sol.materiales = new ArrayList<>(materiales);
        sol.organizacionId = organizacionId;
        sol.contacto = contacto;
        sol.nota = nota;
        sol.estado = Estado.PENDIENTE;
        sol.creadaEn = Instant.now();
        sol.consentimientoEn = sol.creadaEn;
        return sol;
    }

    public static Solicitud nueva(SolicitudSemilla s, Ciudadano ciudadano) {
        if (s.estado().esFinal() != (s.finalizadaEn() != null)) {
            throw new IllegalArgumentException("finalizadaEn inconsistente con el estado");
        }
        if (s.finalizadaEn() != null && s.finalizadaEn().isBefore(s.creadaEn())) {
            throw new IllegalArgumentException("finalizadaEn anterior a creadaEn");
        }
        if (s.respondidaEn() != null && s.estado() == Estado.PENDIENTE) {
            throw new IllegalArgumentException("respondidaEn en una pendiente");
        }
        if (s.respondidaEn() != null && s.respondidaEn().isBefore(s.creadaEn())) {
            throw new IllegalArgumentException("respondidaEn anterior a creadaEn");
        }
        var sol = new Solicitud();
        sol.ciudadano = ciudadano;
        sol.direccion = s.direccion();
        sol.referencia = s.referencia();
        sol.ponerUbicacion(s.ubicacion());
        sol.materiales = new ArrayList<>(s.materiales());
        sol.organizacionId = s.organizacionId();
        sol.contacto = s.contacto();
        sol.nota = s.nota();
        sol.estado = s.estado();
        sol.creadaEn = s.creadaEn();
        sol.respondidaEn = s.respondidaEn();
        sol.finalizadaEn = s.finalizadaEn();
        sol.aceptadaEn = s.aceptadaEn();
        return sol;
    }

    public void aceptar(Instant ahora) {
        exigir(estado.permiteAceptar(), "aceptar");
        estado = Estado.EN_CURSO;
        respondidaEn = ahora;
        aceptadaEn = ahora;
    }

    // MigracionAceptadaEn aplica en SQL la regla derivada de SolicitudSemilla.
    public void rechazar(Instant ahora) {
        exigir(estado.permiteRechazar(), "rechazar");
        if (respondidaEn == null) {
            respondidaEn = ahora;
        }
        cerrar(Estado.RECHAZADA, ahora);
    }

    public void completar(Instant ahora) {
        exigir(estado.permiteCompletar(), "completar");
        cerrar(Estado.COMPLETADA, ahora);
    }

    public void cancelar(Instant ahora) {
        exigir(estado.permiteCancelar(), "cancelar");
        cerrar(Estado.CANCELADA, ahora);
    }

    // Baja de la cuenta: quita todo lo que identifica al vecino (dirección
    // exacta, contacto, referencia, nota, mapa). Conserva fechas, estado,
    // materiales y centro para que el historial y las métricas sigan sirviendo.
    public void anonimizar() {
        this.direccion = "Dirección eliminada";
        this.contacto = "Eliminado";
        this.referencia = null;
        this.nota = null;
        this.latitud = null;
        this.longitud = null;
    }

    public Ubicacion ubicacion() {
        return latitud == null || longitud == null ? null
                : new Ubicacion(latitud, longitud);
    }

    private void ponerUbicacion(Ubicacion u) {
        if (u != null) {
            latitud = u.latitud();
            longitud = u.longitud();
        }
    }

    private void exigir(boolean permitido, String accion) {
        if (!permitido) {
            throw new TransicionInvalidaException(estado, accion);
        }
    }

    private void cerrar(Estado destino, Instant ahora) {
        estado = destino;
        finalizadaEn = ahora;
    }
}
