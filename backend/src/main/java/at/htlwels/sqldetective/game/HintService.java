package at.htlwels.sqldetective.game;

import at.htlwels.sqldetective.cases.CaseModel.Hint;
import at.htlwels.sqldetective.cases.CaseModel.LoadedCase;
import at.htlwels.sqldetective.cases.CaseModel.Mission;
import at.htlwels.sqldetective.game.CaseDtos.HintState;
import at.htlwels.sqldetective.game.CaseDtos.HintView;
import at.htlwels.sqldetective.game.ProgressRepository.MissionProgress;
import at.htlwels.sqldetective.game.ProgressService.CaseState;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

/**
 * Gestuftes Hinweissystem (SCRUM-67, F58-F62).
 *
 * Die Stufen stehen je Mission in case.json: Denkanstoss, konkrete Tabelle,
 * SQL-Konzept, Abfragegeruest. Die naechste Stufe gibt es erst nach der
 * vorherigen. Die Komplettloesung (Stufe 5) gibt es erst, wenn alle Stufen
 * erhalten sind und mindestens drei Fehlversuche vorliegen - und nur nach
 * ausdruecklicher Bestaetigung.
 *
 * Die Loesung kommt ausschliesslich von hier, nie ueber die KI
 * (Architekturregel 3). Der MCP-Server gibt nur die Stufen 1 bis 4 heraus.
 *
 * Funktioniert ohne KI-Dienst.
 */
@Service
public class HintService {

    /** In hint_log steht die Komplettloesung als Stufe 5. */
    public static final int SOLUTION_LEVEL = 5;

    public static final int REQUIRED_FAILED_ATTEMPTS = 3;

    private final ProgressService progressService;
    private final ProgressRepository progress;
    private final HintRepository hints;

    public HintService(ProgressService progressService, ProgressRepository progress, HintRepository hints) {
        this.progressService = progressService;
        this.progress = progress;
        this.hints = hints;
    }

    public HintState state(long userId, LoadedCase c) {
        CaseState state = progressService.state(userId, c);
        Mission mission = openMission(c, state);
        if (mission == null) {
            return new HintState(null, null, List.of(), 0, null, 0, REQUIRED_FAILED_ATTEMPTS, false, null,
                    0, null, 0);
        }
        return stateFor(userId, c, mission);
    }

    /** Schaltet die naechste Stufe frei - beim ersten Mal beginnt dabei der Fall. */
    public HintView next(long userId, LoadedCase c) {
        Mission mission = requireOpenMission(userId, c);
        List<Hint> available = sorted(mission);
        List<Integer> received = hints.levels(userId, c.id(), mission.id());

        Hint next = available.stream()
                .filter(h -> !received.contains(h.level()))
                .findFirst()
                .orElseThrow(() -> new RuleException("Für diese Mission hast du schon alle Hinweise."));
        hints.record(userId, c.id(), mission.id(), next.level());
        return new HintView(next.level(), next.text());
    }

    /** Die Komplettloesung (F62) - nur unter den Bedingungen oben. */
    public HintState revealSolution(long userId, LoadedCase c) {
        Mission mission = requireOpenMission(userId, c);
        HintState before = stateFor(userId, c, mission);
        if (before.revealedSolution() == null) {
            if (before.nextLevel() != null) {
                throw new RuleException("Hol dir zuerst alle Hinweise zu dieser Mission.");
            }
            if (before.failedAttempts() < REQUIRED_FAILED_ATTEMPTS) {
                throw new RuleException("Die Lösung gibt es erst nach " + REQUIRED_FAILED_ATTEMPTS
                        + " Fehlversuchen. Bisher: " + before.failedAttempts() + ".");
            }
            hints.record(userId, c.id(), mission.id(), SOLUTION_LEVEL);
        }
        return stateFor(userId, c, mission);
    }

    private HintState stateFor(long userId, LoadedCase c, Mission mission) {
        List<Hint> available = sorted(mission);
        List<Integer> received = hints.levels(userId, c.id(), mission.id());

        List<HintView> given = available.stream()
                .filter(h -> received.contains(h.level()))
                .map(h -> new HintView(h.level(), h.text()))
                .toList();
        Integer nextLevel = available.stream()
                .map(Hint::level)
                .filter(level -> !received.contains(level))
                .findFirst()
                .orElse(null);
        int failed = progress.findMissions(userId, c.id()).stream()
                .filter(m -> m.missionId().equals(mission.id()) && !m.solved())
                .mapToInt(MissionProgress::attempts)
                .findFirst()
                .orElse(0);
        boolean revealed = received.contains(SOLUTION_LEVEL);
        int maxReceived = received.stream().mapToInt(Integer::intValue).max().orElse(0);

        return new HintState(
                mission.id(),
                c.definition().missions().indexOf(mission) + 1,
                given,
                available.size(),
                nextLevel,
                failed,
                REQUIRED_FAILED_ATTEMPTS,
                !revealed && nextLevel == null && failed >= REQUIRED_FAILED_ATTEMPTS,
                revealed ? mission.solution() : null,
                XpRules.missionXp(maxReceived),
                nextLevel == null ? null : XpRules.missionXp(nextLevel),
                XpRules.missionXp(SOLUTION_LEVEL));
    }

    private Mission requireOpenMission(long userId, LoadedCase c) {
        CaseState state = progressService.state(userId, c);
        if (state.status() == CaseStatus.AVAILABLE) {
            state = progressService.start(userId, c);
        }
        Mission mission = openMission(c, state);
        if (mission == null) {
            throw new RuleException("Gerade ist keine Mission offen.");
        }
        return mission;
    }

    /** Vor dem ersten Start ist die erste Mission die offene. */
    private static Mission openMission(LoadedCase c, CaseState state) {
        if (state.status() == CaseStatus.AVAILABLE) {
            return c.definition().missions().get(0);
        }
        if (state.status() == CaseStatus.SOLVED || state.currentMissionId() == null) {
            return null;
        }
        return c.definition().mission(state.currentMissionId()).orElse(null);
    }

    private static List<Hint> sorted(Mission mission) {
        return mission.hints().stream().sorted(Comparator.comparingInt(Hint::level)).toList();
    }
}
