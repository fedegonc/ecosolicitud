# EcoSolicitud

Aplicación web para pedir el retiro de reciclables a domicilio en **Rivera** y
**Sant'Ana do Livramento**. El vecino carga qué materiales tiene y dónde, el
centro de acopio acepta el pedido desde un tablero tipo Kanban y la solicitud
avanza por estados hasta completarse. Interfaz en **español y portugués**.

## Funcionalidades

- **Portada** con selector de ciudad, centros de acopio con mapa, consejos de
  reciclaje y comunidad.
- **Solicitudes de retiro**: materiales (plástico, cartón, vidrio, metal,
  electrónicos), dirección con pin en mapa, estados *Pendiente → Aceptada →
  En curso → Completada* (o *Cancelada/Rechazada*), versión optimista contra
  ediciones simultáneas.
- **Tablero Kanban** para las organizaciones, con transiciones validadas.
- **Avisos** por cambio de estado, con página de no leídos.
- **Cuentas**: registro de vecinos con recuperación por código, perfiles de
  organización y modo demostración con cuenta administradora.
- Guía de reciclaje, artículos de comunidad, estadísticas e informe.

## Stack

Java 21 · Spring Boot 3.5 · Spring MVC + Thymeleaf · HTMX · Spring Security ·
Spring Data JPA · H2 (desarrollo) / PostgreSQL (producción) · Leaflet (mapas) ·
Lombok · Maven.

## Desarrollo

```bash
mvn spring-boot:run
```

Levanta en `http://localhost:8080` con el perfil `dev`: base **H2 en archivo**
(`./data/ecosolicitud`), datos de demostración sembrados automáticamente si la
base está vacía y modo demo habilitado.

Credenciales de prueba (solo dev/demo):

| Rol | Usuario | Clave |
|---|---|---|
| Centro (Rivera) | `renacer-norte` | `centro-demo` |
| Centro (Livramento) | `novo-horizonte` | `centro-demo` |
| Vecino | registro público en `/cuenta/registrar` | la que elijas |
| Administrador demo | `MODO_ADMIN_USER` | `MODO_ADMIN_PASSWORD` |

La clave de los centros se ajusta con
`--ecosolicitud.cuentas.clave-centros=...` (por defecto `centro-demo`).

## Verificación

```bash
mvn verify    # tests + Checkstyle + SpotBugs + JaCoCo
```

## Docker / producción

```bash
docker build -t ecosolicitud .
docker run -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=prod \
  -e DATABASE_URL=jdbc:postgresql://... \
  -e DATABASE_USER=... \
  -e DATABASE_PASSWORD=... \
  ecosolicitud
```

Perfil `prod`: PostgreSQL vía `DATABASE_URL`/`DATABASE_USER`/`DATABASE_PASSWORD`,
sin datos de demostración ni modo admin salvo configuración explícita.

Variables relevantes: `PORT`, `MODO_ADMIN_USER`, `MODO_ADMIN_PASSWORD`,
`MAIL_HOST`/`MAIL_USERNAME`/`MAIL_PASSWORD` (recuperación de clave y avisos),
`CUESTIONARIO_DESTINO`.

## Estructura

```
src/main/java/com/ecosolicitud/
  cuenta/        usuarios, roles, login, recuperación
  solicitud/     ciclo de vida, tablero, avisos
  organizacion/  centros de acopio y sus materiales
  comunidad/     publicaciones y recicladores
  guia/          artículos de guía de reciclaje
  estadisticas/  métricas
  demo/          datos y reinicio de demostración
  shared/        catálogo de materiales, utilidades
src/main/resources/
  templates/     Thymeleaf (portada + secciones por rol)
  static/css/    app.css — única hoja de estilos propia
  messages*.properties  textos ES/PT
```

## Documentación

`docs/` contiene el material de análisis y diseño del proyecto: SRS,
arquitectura, modelo de datos, casos de uso UML, contratos, pseudocódigo y
decisiones de diseño.
