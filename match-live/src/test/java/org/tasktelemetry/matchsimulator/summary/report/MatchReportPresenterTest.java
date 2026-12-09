package org.tasktelemetry.matchsimulator.summary.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;
import org.tasktelemetry.matchsimulator.summary.ScoredGoal;
import org.tasktelemetry.matchsimulator.summary.TimedOccurrence;

class MatchReportPresenterTest {

    private static final String HOME = "Casa";
    private static final String AWAY = "Ospite";

    private final MatchReportPresenter presenter = MatchReportPresenter.italian();
    private final Player homeForward = player("Rossi", Role.FORWARD);
    private final Player homeMidfielder = player("Bianchi", Role.MIDFIELDER);
    private final Player awayForward = player("Verdi", Role.FORWARD);
    private final Player awayDefender = player("Neri", Role.DEFENDER);
    private final Player awayGoalkeeper = player("Gialli", Role.GOALKEEPER);

    @Test
    void aMatchWithoutOccurrencesHasAnEmptyReport() {
        MatchReportView view = presenter.reportOf(summaryOf(List.of(), List.of()), HOME, AWAY);

        assertThat(view.sections()).isEmpty();
    }

    @Test
    void goalsAreListedByTeamWithMinuteScorerAndThePenaltyMark() {
        List<ScoredGoal> goals = List.of(
                new ScoredGoal(MatchSide.AWAY, awayForward, firstHalf(120), false),
                new ScoredGoal(MatchSide.HOME, homeForward, firstHalf(754), true),
                new ScoredGoal(MatchSide.HOME, homeMidfielder, secondHalf(3000), false));

        MatchReportView view = presenter.reportOf(summaryOf(goals, List.of()), HOME, AWAY);

        assertThat(view.sections()).hasSize(1);
        ReportSection section = view.sections().get(0);
        assertThat(section.title()).isEqualTo("Gol");
        assertThat(section.lines()).containsExactly("12' Rossi (Casa, rigore)", "90+5' Bianchi (Casa)",
                "2' Verdi (Ospite)");
    }

    @Test
    void cardsInjuriesAndSubstitutionsHaveTheirSectionInTheFixedOrder() {
        List<TimedOccurrence> occurrences = List.of(
                new TimedOccurrence.Substitution(MatchSide.AWAY, firstHalf(1260), awayDefender, awayGoalkeeper),
                new TimedOccurrence.Dismissal(MatchSide.HOME, secondHalf(300), homeMidfielder, true),
                new TimedOccurrence.YellowCard(MatchSide.HOME, firstHalf(600), homeMidfielder),
                new TimedOccurrence.Injury(MatchSide.AWAY, firstHalf(1200), awayDefender, InjurySeverity.SERIOUS),
                new TimedOccurrence.Dismissal(MatchSide.AWAY, secondHalf(600), awayForward, false));

        MatchReportView view = presenter.reportOf(summaryOf(List.of(), occurrences), HOME, AWAY);

        assertThat(view.sections()).extracting(ReportSection::title)
                .containsExactly("Ammoniti", "Espulsi", "Infortunati", "Sostituzioni");
        assertThat(view.sections().get(0).lines()).containsExactly("10' Bianchi (Casa)");
        assertThat(view.sections().get(1).lines()).containsExactly("50' Bianchi (Casa, doppia ammonizione)",
                "55' Verdi (Ospite)");
        assertThat(view.sections().get(2).lines()).containsExactly("20' Neri (Ospite, grave)");
        assertThat(view.sections().get(3).lines()).containsExactly("21' esce Neri, entra Gialli (Ospite)");
    }

    @Test
    void everyReportTextHasItsItalianMessage() {
        UserMessages italian = UserMessages.italian();

        for (ReportText text : ReportText.values()) {
            assertThat(italian.has(text)).as(text.name()).isTrue();
        }
        for (InjurySeverity severity : InjurySeverity.values()) {
            assertThat(italian.has(severity)).as(severity.name()).isTrue();
        }
    }

    private MatchSummary summaryOf(List<ScoredGoal> goals, List<TimedOccurrence> occurrences) {
        MatchSummary empty = new MatchSummaryCalculator().summarize(List.of());
        return new MatchSummary(goals, empty.home(), empty.away(), null, List.of(), occurrences);
    }

    private MatchTime firstHalf(int seconds) {
        return new MatchTime(MatchPeriod.FIRST_HALF, seconds);
    }

    private MatchTime secondHalf(int seconds) {
        return new MatchTime(MatchPeriod.SECOND_HALF, seconds);
    }

    private static Player player(String name, Role role) {
        PlayerAttributes attributes = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }
}
