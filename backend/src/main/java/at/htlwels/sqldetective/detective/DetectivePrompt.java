package at.htlwels.sqldetective.detective;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Der Systemprompt des KI-Detektivs. Er steht als Text in
 * src/main/resources/detective/system-prompt.md, damit das Team ihn ohne
 * Java-Kenntnisse lesen und anpassen kann. Er legt fest, wie der Detektiv hilft
 * und was er nie tut (Loesungsschutz, F57, F75, F117).
 */
@Component
public class DetectivePrompt {

    static final String SYSTEM_PROMPT = "detective/system-prompt.md";

    private final String system;

    public DetectivePrompt() {
        try {
            this.system = new ClassPathResource(SYSTEM_PROMPT).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Systemprompt " + SYSTEM_PROMPT + " fehlt", e);
        }
    }

    public String system() {
        return system;
    }
}
