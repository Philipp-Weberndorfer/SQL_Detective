package at.htlwels.sqldetective.mcp.protocol;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Nur das Backend darf den MCP-Server aufrufen (AE-07).
 *
 * Jede Anfrage braucht "Authorization: Bearer <MCP_SHARED_SECRET>". Ohne
 * gesetzten Schluessel wird alles abgewiesen - lieber kein KI-Detektiv als ein
 * offener Zugang zu den Spielstaenden. Der Vergleich laeuft in konstanter Zeit.
 */
@Component
public class SharedSecretFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(SharedSecretFilter.class);

    private final byte[] expected;

    public SharedSecretFilter(@Value("${mcp.shared-secret:}") String secret) {
        this.expected = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (expected.length == 0) {
            log.error("MCP_SHARED_SECRET ist leer - der MCP-Server weist alle Anfragen ab");
        }
    }

    /** Nur das Lebenszeichen fuer den Docker-Healthcheck ist ohne Schluessel erreichbar (SCRUM-97). */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "GET".equals(request.getMethod()) && HealthController.PATH.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        String token = header != null && header.startsWith("Bearer ") ? header.substring("Bearer ".length()) : "";
        byte[] given = token.getBytes(StandardCharsets.UTF_8);

        if (expected.length == 0 || !MessageDigest.isEqual(expected, given)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        chain.doFilter(request, response);
    }
}
