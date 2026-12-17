package at.htlwels.sqldetective.profile;

import at.htlwels.sqldetective.auth.AuthService;
import at.htlwels.sqldetective.cases.CaseModel.LoadedCase;
import at.htlwels.sqldetective.cases.CaseRegistry;
import at.htlwels.sqldetective.game.XpRules;
import at.htlwels.sqldetective.profile.ProfileRepository.PlayerRow;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Stand des angemeldeten Spielers ueber alle Faelle (SCRUM-75, F83): XP, Level
 * und geloeste Faelle. Grundlage fuer Dashboard (SCRUM-34) und Profil (SCRUM-31).
 */
@RestController
@RequestMapping("/api/me")
public class ProfileController {

    /**
     * @param levelStartXp ab so vielen XP gilt das aktuelle Level
     * @param nextLevelXp  ab so vielen XP beginnt das naechste Level, null auf dem hoechsten
     */
    public record PlayerSummary(
            String username,
            String displayName,
            LocalDateTime memberSince,
            int xp,
            int level,
            int levelStartXp,
            Integer nextLevelXp,
            List<SolvedCase> solvedCases,
            int casesTotal
    ) {
    }

    public record SolvedCase(String caseId, String number, String title, LocalDateTime solvedAt, int xp) {
    }

    private final ProfileRepository profiles;
    private final CaseRegistry cases;
    private final AuthService users;

    public ProfileController(ProfileRepository profiles, CaseRegistry cases, AuthService users) {
        this.profiles = profiles;
        this.cases = cases;
        this.users = users;
    }

    @GetMapping("/summary")
    @Operation(summary = "XP, Level und geloeste Faelle des angemeldeten Spielers",
            description = "Level = 1 + abgerundet(XP / 150), hoechstens 20.")
    @ApiResponse(responseCode = "401", description = "Nicht angemeldet")
    public PlayerSummary summary(Authentication auth) {
        long userId = users.getByUsername(auth.getName()).id();
        PlayerRow player = profiles.player(userId);
        int level = XpRules.level(player.xp());

        List<SolvedCase> solved = profiles.solvedCases(userId).stream()
                .flatMap(row -> find(row.caseId())
                        .map(c -> new SolvedCase(c.id(), c.id().substring("case-".length()), c.definition().title(),
                                row.solvedAt(), row.xp()))
                        .stream())
                .toList();

        return new PlayerSummary(player.username(), player.displayName(), player.createdAt(), player.xp(), level,
                XpRules.levelStartXp(level), XpRules.nextLevelXp(level), solved, cases.all().size());
    }

    /** Ein Fall, der inzwischen aus cases/ entfernt wurde, wird uebersprungen. */
    private Optional<LoadedCase> find(String caseId) {
        return cases.all().stream().filter(c -> c.id().equals(caseId)).findFirst();
    }
}
