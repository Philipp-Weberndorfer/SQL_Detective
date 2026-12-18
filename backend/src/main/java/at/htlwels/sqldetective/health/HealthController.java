package at.htlwels.sqldetective.health;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Health-Endpunkt (F137, SCRUM-24, SCRUM-97).
 *
 * "UP", solange beide Datenbanken erreichbar sind - der Docker-Healthcheck
 * haengt daran. MCP-Server und KI-Schluessel werden nur gemeldet: ohne sie
 * laeuft alles ausser dem Chat, das Spiel bleibt also "UP".
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final SystemStatus system;

    public HealthController(SystemStatus system) {
        this.system = system;
    }

    @GetMapping
    @Operation(summary = "Zustand von Datenbanken, MCP-Server und KI-Detektiv (offen, ohne Anmeldung)",
            description = "status ist UP, wenn beide Datenbanken erreichbar sind. mcpServer (UP/DOWN) und "
                    + "ai (CONFIGURED/NOT_CONFIGURED) betreffen nur den Chat.")
    @ApiResponse(responseCode = "200", description = "Beide Datenbanken erreichbar")
    @ApiResponse(responseCode = "503", description = "Mindestens eine Datenbank nicht erreichbar")
    public ResponseEntity<Map<String, Object>> health() {
        String app = system.appDatabase();
        String game = system.gameDatabase();
        boolean up = SystemStatus.UP.equals(app) && SystemStatus.UP.equals(game);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", up ? SystemStatus.UP : SystemStatus.DOWN);
        body.put("appDatabase", app);
        body.put("gameDatabase", game);
        body.put("mcpServer", system.mcpServer());
        body.put("ai", system.aiConfigured() ? "CONFIGURED" : "NOT_CONFIGURED");
        return ResponseEntity.status(up ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
