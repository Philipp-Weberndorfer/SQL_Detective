package at.htlwels.sqldetective.query;

import at.htlwels.sqldetective.query.QueryLogRepository.ErrorType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** SCRUM-80: Geht das Protokollieren schief, darf das die Abfrage nicht scheitern lassen. */
class QueryLogRepositoryTest {

    @Test
    @DisplayName("Ein Datenbankfehler beim Protokollieren wird geschluckt und nur geloggt")
    void writeFailureIsSwallowed() {
        JdbcTemplate broken = mock(JdbcTemplate.class);
        when(broken.update(anyString(), any(Object[].class)))
                .thenThrow(new DataAccessResourceFailureException("Anwendungsdatenbank weg"));
        QueryLogRepository log = new QueryLogRepository(broken, new ObjectMapper());

        assertThatCode(() -> log.success(1, "case-001", "m1", "SELECT 1", List.of("x"), 1, 3))
                .doesNotThrowAnyException();
        assertThatCode(() -> log.failure(1, "case-001", "m1", "DROP x", ErrorType.VALIDATION, "nein", null, 1))
                .doesNotThrowAnyException();
    }
}
