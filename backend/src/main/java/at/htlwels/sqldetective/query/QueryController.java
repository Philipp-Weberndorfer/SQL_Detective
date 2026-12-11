package at.htlwels.sqldetective.query;

import at.htlwels.sqldetective.auth.AuthService;
import at.htlwels.sqldetective.cases.CaseModel.LoadedCase;
import at.htlwels.sqldetective.cases.CaseRegistry;
import at.htlwels.sqldetective.game.CaseStatus;
import at.htlwels.sqldetective.game.MissionOutcome;
import at.htlwels.sqldetective.game.MissionService;
import at.htlwels.sqldetective.game.ProgressService;
import at.htlwels.sqldetective.game.ProgressService.CaseState;
import at.htlwels.sqldetective.query.QueryDtos.QueryRequest;
import at.htlwels.sqldetective.query.QueryDtos.QueryResult;
import at.htlwels.sqldetective.query.QueryLogRepository.ErrorType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpunkt, ueber den der SQL-Editor Abfragen ausfuehrt (F24, F26, F27).
 *
 * Nur fuer angemeldete Benutzer (SecurityConfig). Fehler werden zentral im
 * ApiExceptionHandler in lesbare Antworten umgewandelt. Jede Abfrage landet -
 * erfolgreich oder nicht - im Protokoll (F120-F122).
 */
@RestController
@RequestMapping("/api/queries")
public class QueryController {

    private final QueryService queryService;
    private final CaseRegistry cases;
    private final MissionService missions;
    private final ProgressService progress;
    private final QueryLogRepository queryLog;
    private final AuthService users;

    public QueryController(QueryService queryService, CaseRegistry cases, MissionService missions,
                           ProgressService progress, QueryLogRepository queryLog, AuthService users) {
        this.queryService = queryService;
        this.cases = cases;
        this.missions = missions;
        this.progress = progress;
        this.queryLog = queryLog;
        this.users = users;
    }

    @PostMapping
    @Operation(summary = "SQL-Abfrage gegen die Ermittlungsdatenbank eines Falls ausfuehren",
            description = "Nur eine einzelne lesende Abfrage (SELECT oder WITH) auf die Tabellen des Falls. "
                    + "Hoechstens 500 Zeilen, Abbruch nach dem konfigurierten Zeitlimit.")
    @ApiResponse(responseCode = "200", description = "Spalten und Zeilen, dazu das Ergebnis der Missionspruefung; "
            + "ein leeres Ergebnis ist kein Fehler")
    @ApiResponse(responseCode = "400", description = "Abfrage abgewiesen (VALIDATION) oder von PostgreSQL abgelehnt (SQL)")
    @ApiResponse(responseCode = "401", description = "Nicht angemeldet")
    @ApiResponse(responseCode = "404", description = "Unbekannter Fall")
    @ApiResponse(responseCode = "408", description = "Zeitlimit ueberschritten (TIMEOUT)")
    public QueryResult execute(@Valid @RequestBody QueryRequest request, Authentication auth) {
        LoadedCase c = cases.get(request.caseId());
        long userId = users.getByUsername(auth.getName()).id();
        String sql = request.sql();
        long start = System.nanoTime();

        QueryResult result;
        try {
            result = queryService.execute(c.schema(), sql);
        } catch (InvalidQueryException e) {
            logFailure(userId, c, sql, ErrorType.VALIDATION, e.getMessage(), null, start);
            throw e;
        } catch (QueryTimeoutException e) {
            logFailure(userId, c, sql, ErrorType.TIMEOUT, e.getMessage(), null, start);
            throw e;
        } catch (SqlExecutionException e) {
            logFailure(userId, c, sql, ErrorType.SQL, e.getMessage(), e.sqlState(), start);
            throw e;
        }

        // Jede Abfrage im Fall wird automatisch gegen die offene Mission geprueft (F44)
        MissionOutcome outcome = missions.evaluate(userId, c, result.columns(), result.rows(), result.truncated());
        String missionId = outcome != null ? outcome.missionId() : openMission(userId, c);
        queryLog.success(userId, c.id(), missionId, sql, result.columns(), result.rowCount(), result.durationMs());
        return result.withMission(outcome);
    }

    private void logFailure(long userId, LoadedCase c, String sql, ErrorType type, String message,
                            String sqlState, long startNanos) {
        long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
        queryLog.failure(userId, c.id(), openMission(userId, c), sql, type, message, sqlState, durationMs);
    }

    /** Die Mission, an der der Spieler gerade arbeitet - vor dem ersten Start die erste. */
    private String openMission(long userId, LoadedCase c) {
        CaseState state = progress.state(userId, c);
        if (state.status() == CaseStatus.AVAILABLE) {
            return c.definition().missions().get(0).id();
        }
        return state.currentMissionId();
    }
}
