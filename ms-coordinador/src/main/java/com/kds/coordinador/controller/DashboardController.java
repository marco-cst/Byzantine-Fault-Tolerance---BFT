package com.kds.coordinador.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Publica el panel de monitoreo en la raiz y en /coordinador.
 */
@Controller
public class DashboardController {

    @GetMapping({"/", "/coordinador"})
    public String panel() {
        return "forward:/dashboard.html";
    }

    @GetMapping("/consenso")
    public String consenso() {
        return "forward:/consenso.html";
    }

    @GetMapping("/bizantino")
    public String bizantino() {
        return "forward:/bizantino.html";
    }

    @GetMapping("/comparacion")
    public String comparacion() {
        return "forward:/comparacion.html";
    }
}
