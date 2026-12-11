package at.htlwels.sqldetective.mcp.data;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Liest beim Start den oeffentlichen Teil aller Faelle aus cases/ (schreibgeschuetzt
 * eingehaengt). Die Faelle prueft und laedt das Backend - hier wird nur gelesen,
 * was die Tools brauchen.
 */
@Component
public class CaseCatalog {

    private static final Logger log = LoggerFactory.getLogger(CaseCatalog.class);

    public static final Pattern CASE_ID = Pattern.compile("case-\\d{3}");

    private final ObjectMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final Map<String, PublicCase> cases;

    public CaseCatalog(@Value("${mcp.cases-dir:}") String casesDir) {
        Path dir = resolve(casesDir);
        Map<String, PublicCase> loaded = new LinkedHashMap<>();
        if (Files.isDirectory(dir)) {
            try (Stream<Path> folders = Files.list(dir)) {
                for (Path folder : folders.filter(Files::isDirectory).sorted().toList()) {
                    read(folder).ifPresent(c -> loaded.put(c.id(), c));
                }
            } catch (IOException e) {
                throw new IllegalStateException("Fallordner " + dir + " ist nicht lesbar", e);
            }
        } else {
            log.warn("Fallordner {} existiert nicht - es gibt keine Faelle", dir.toAbsolutePath());
        }
        this.cases = Collections.unmodifiableMap(loaded);
        log.info("{} Fall/Faelle fuer den KI-Detektiv: {}", cases.size(), cases.keySet());
    }

    public Optional<PublicCase> find(String caseId) {
        return Optional.ofNullable(caseId).map(cases::get);
    }

    public List<PublicCase> all() {
        return List.copyOf(cases.values());
    }

    private Optional<PublicCase> read(Path folder) {
        Path json = folder.resolve("case.json");
        String name = folder.getFileName().toString();
        if (!CASE_ID.matcher(name).matches() || !Files.isRegularFile(json)) {
            return Optional.empty();
        }
        try {
            PublicCase c = mapper.readValue(json.toFile(), PublicCase.class);
            if (!name.equals(c.id()) || c.missions() == null || c.missions().isEmpty()) {
                log.warn("Fall {} wird uebersprungen: id oder Missionen fehlen", name);
                return Optional.empty();
            }
            return Optional.of(c);
        } catch (IOException e) {
            log.warn("Fall {} wird uebersprungen: {}", name, e.getMessage());
            return Optional.empty();
        }
    }

    /** Leer = ../cases (Start aus mcp-server/) bzw. cases (Start aus der Projektwurzel). */
    private static Path resolve(String casesDir) {
        if (casesDir != null && !casesDir.isBlank()) {
            return Path.of(casesDir);
        }
        Path fromModule = Path.of("..", "cases");
        return Files.isDirectory(fromModule) ? fromModule : Path.of("cases");
    }
}
