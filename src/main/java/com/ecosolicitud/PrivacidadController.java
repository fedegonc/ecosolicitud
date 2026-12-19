package com.ecosolicitud;

import com.ecosolicitud.shared.Rutas;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

// Aviso de privacidad estático: responsable, datos tratados, finalidad,
// derechos del titular y retención. Texto en messages (es y pt), pendiente
// de revisión legal (Ley 18.331 de Uruguay y LGPD de Brasil).
@Controller
class PrivacidadController {

    @GetMapping(Rutas.PRIVACIDAD)
    String privacidad() {
        return "secciones/privacidad";
    }
}
