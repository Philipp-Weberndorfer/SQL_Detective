package at.htlwels.sqldetective.mcp.protocol;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Lebenszeichen fuer den Docker-Healthcheck (SCRUM-97).
 *
 * Ohne Schluessel erreichbar, verraet aber nichts ausser "UP" - keine Daten,
 * keine Konfiguration. Alle Tools bleiben hinter dem SharedSecretFilter.
 */
@RestController
public class HealthController {

    public static final String PATH = "/health";

    @GetMapping(PATH)
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
