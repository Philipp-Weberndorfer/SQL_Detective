package at.htlwels.sqldetective.detective;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Die Systemprompts des KI-Detektivs. Sie stehen als Text unter
 * src/main/resources/detective/, damit das Team sie ohne Java-Kenntnisse lesen
 * und anpassen kann. Sie legen fest, wie der Detektiv hilft und was er nie tut
 * (Loesungsschutz, F57, F64, F75, F117).
 */
@Component
public class DetectivePrompt {

    static final String SYSTEM_PROMPT = "detective/system-prompt.md";
    static final String ERROR_COACH_PROMPT = "detective/error-coach-prompt.md";

    private final String system;
    private final String errorCoach;

    public DetectivePrompt() {
        this.system = read(SYSTEM_PROMPT);
        this.errorCoach = read(ERROR_COACH_PROMPT);
    }

    /** Fuer den Chat (SCRUM-66). */
    public String system() {
        return system;
    }

    /** Fuer den AI SQL Error Coach (SCRUM-68). */
    public String errorCoach() {
        return errorCoach;
    }

    private static String read(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Prompt " + path + " fehlt", e);
        }
    }
}
