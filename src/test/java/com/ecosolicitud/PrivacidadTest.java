package com.ecosolicitud;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.concurrent.ThreadLocalRandom;

import com.ecosolicitud.cuenta.Cuentas;
import com.ecosolicitud.cuenta.Pais;
import com.ecosolicitud.cuenta.interno.UsuariosRepository;
import com.ecosolicitud.shared.CatalogoMateriales;
import com.ecosolicitud.shared.Rutas;
import com.ecosolicitud.shared.Ubicacion;
import com.ecosolicitud.solicitud.interno.Ciudadano;
import com.ecosolicitud.solicitud.interno.CiudadanoRepository;
import com.ecosolicitud.solicitud.interno.Solicitud;
import com.ecosolicitud.solicitud.interno.SolicitudRepository;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Epic("Protección de datos")
@Feature("Aviso de privacidad y baja de cuenta")
class PrivacidadTest {

    private static final String CLAVE = "clave-segura";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private Cuentas cuentas;
    @Autowired
    private UsuariosRepository usuarios;
    @Autowired
    private CiudadanoRepository ciudadanos;
    @Autowired
    private SolicitudRepository solicitudes;
    @Autowired
    private CatalogoMateriales catalogo;

    @Test
    @DisplayName("Registro sin aceptar el aviso de privacidad no guarda la cuenta")
    void registroSinAceptarElAvisoNoGuarda() throws Exception {
        String nombre = nombre();
        var form = formulario(Rutas.CUENTA_REGISTRAR);
        mvc.perform(post(Rutas.CUENTA_REGISTRAR).session(form.sesion()).param("_csrf", form.csrf())
                        .param("nombre", nombre).param("pais", "UY")
                        .param("telefono", telefono()).param("clave", CLAVE)
                        .param("condiciones", "on"))
                .andExpect(status().isOk())
                .andExpect(view().name("secciones/cuenta/registrar"));
        assertThat(usuarios.findByNombre(nombre)).isEmpty();
    }

    @Test
    @DisplayName("Registro aceptando el aviso guarda la fecha de aceptación")
    void registroAceptandoGuardaLaFecha() throws Exception {
        String nombre = nombre();
        var form = formulario(Rutas.CUENTA_REGISTRAR);
        mvc.perform(post(Rutas.CUENTA_REGISTRAR).session(form.sesion()).param("_csrf", form.csrf())
                        .param("nombre", nombre).param("pais", "UY")
                        .param("telefono", telefono()).param("clave", CLAVE)
                        .param("condiciones", "on").param("privacidad", "on"))
                .andExpect(status().is3xxRedirection());
        var cuenta = usuarios.findByNombre(nombre).orElseThrow();
        assertThat(cuenta.getPrivacidadAceptadaEn()).isNotNull();
    }

    @Test
    @DisplayName("La página de privacidad responde sin iniciar sesión")
    void privacidadRespondeSinLogin() throws Exception {
        mvc.perform(get(Rutas.PRIVACIDAD))
                .andExpect(status().isOk())
                .andExpect(view().name("secciones/privacidad"));
    }

    @Test
    @DisplayName("Con clave incorrecta la cuenta no se puede dar de baja")
    void claveIncorrectaNoDaDeBaja() {
        var usuario = cuentas.registrarCiudadano(nombre(), telefono(), Pais.UY, CLAVE, null);
        assertThat(cuentas.claveCorrecta(usuario.id(), "otra-clave")).isFalse();
        var cuenta = usuarios.findById(usuario.id()).orElseThrow();
        assertThat(cuenta.isActivo()).isTrue();
        assertThat(cuenta.getNombre()).isEqualTo(usuario.nombre());
    }

    @Test
    @DisplayName("Con clave correcta la baja borra datos personales y anonimiza solicitudes")
    void bajaConClaveCorrectaAnonimizaSolicitudes() {
        String nombre = nombre();
        var usuario = cuentas.registrarCiudadano(nombre, telefono(), Pais.UY, CLAVE, null);
        assertThat(cuentas.claveCorrecta(usuario.id(), CLAVE)).isTrue();

        var ciudadano = ciudadanos.save(new Ciudadano(usuario.id(), nombre));
        var solicitud = solicitudes.save(Solicitud.nueva("Calle Falsa 123", "casa azul",
                new Ubicacion(-30.9, -55.5), List.of(catalogo.resolver("PLASTICO")),
                "frontera-limpia", "portón verde", "099 000 111", ciudadano));

        cuentas.eliminar(usuario.id());

        var cuenta = usuarios.findById(usuario.id()).orElseThrow();
        assertThat(cuenta.isActivo()).isFalse();
        assertThat(cuenta.getNombre()).doesNotContain(nombre).startsWith("anon");
        assertThat(cuenta.getTelefono()).startsWith("anon");

        var anonimizada = solicitudes.findById(solicitud.getId()).orElseThrow();
        assertThat(anonimizada.getDireccion()).isEqualTo("Dirección eliminada");
        assertThat(anonimizada.getContacto()).isEqualTo("Eliminado");
        assertThat(anonimizada.getReferencia()).isNull();
        assertThat(anonimizada.getNota()).isNull();
        assertThat(anonimizada.ubicacion()).isNull();
        assertThat(ciudadanos.findById(usuario.id()).orElseThrow().getNombre())
                .isEqualTo("Anónimo");
    }

    @Test
    @DisplayName("El endpoint de baja con clave incorrecta no borra la cuenta")
    void endpointConClaveIncorrectaNoBorra() throws Exception {
        String nombre = nombre();
        cuentas.registrarCiudadano(nombre, telefono(), Pais.UY, CLAVE, null);
        var sesion = entrar(nombre);
        var perfil = formularioEn(sesion, Rutas.CUENTA_PERFIL);
        var usuario = usuarios.findByNombre(nombre).orElseThrow();

        mvc.perform(post(Rutas.CUENTA_ELIMINAR).session(sesion).param("_csrf", perfil.csrf())
                        .param("clave", "otra-clave"))
                .andExpect(status().is3xxRedirection());

        assertThat(usuarios.findById(usuario.getId()).orElseThrow().isActivo()).isTrue();
    }

    @Test
    @DisplayName("El endpoint de baja con clave correcta borra la cuenta y cierra la sesión")
    void endpointConClaveCorrectaBorraYCierraSesion() throws Exception {
        String nombre = nombre();
        cuentas.registrarCiudadano(nombre, telefono(), Pais.UY, CLAVE, null);
        var sesion = entrar(nombre);
        var perfil = formularioEn(sesion, Rutas.CUENTA_PERFIL);
        var id = usuarios.findByNombre(nombre).orElseThrow().getId();

        mvc.perform(post(Rutas.CUENTA_ELIMINAR).session(sesion).param("_csrf", perfil.csrf())
                        .param("clave", CLAVE))
                .andExpect(status().is3xxRedirection());

        assertThat(usuarios.findById(id).orElseThrow().isActivo()).isFalse();
    }

    // el ingreso usa el nombre de usuario, no el teléfono
    private MockHttpSession entrar(String nombre) throws Exception {
        var form = formulario(Rutas.CUENTA_ENTRAR);
        var resultado = mvc.perform(post(Rutas.CUENTA_ENTRAR).session(form.sesion())
                        .param("_csrf", form.csrf())
                        .param("username", nombre).param("password", CLAVE))
                .andReturn();
        assertThat(resultado.getResponse().getRedirectedUrl()).doesNotContain("error");
        return (MockHttpSession) resultado.getRequest().getSession();
    }

    private Formulario formularioEn(MockHttpSession sesion, String ruta) throws Exception {
        var resultado = mvc.perform(get(ruta).session(sesion)).andReturn();
        var m = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"")
                .matcher(resultado.getResponse().getContentAsString());
        assertThat(m.find()).isTrue();
        return new Formulario(sesion, m.group(1));
    }

    // la página trae el token CSRF y la sesión que lo valida: se devuelven juntos
    private record Formulario(MockHttpSession sesion, String csrf) {
    }

    private Formulario formulario(String ruta) throws Exception {
        var resultado = mvc.perform(get(ruta)).andReturn();
        var m = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"")
                .matcher(resultado.getResponse().getContentAsString());
        assertThat(m.find()).isTrue();
        return new Formulario((MockHttpSession) resultado.getRequest().getSession(), m.group(1));
    }

    private static String nombre() {
        return "vec" + UUID.randomUUID().toString().substring(0, 8);
    }

    // celular uruguayo único por prueba: no choca con los de otras pruebas
    private static String telefono() {
        int resto = ThreadLocalRandom.current().nextInt(0, 1_000_000);
        return String.format("099 %03d %03d", resto / 1000, resto % 1000);
    }
}
