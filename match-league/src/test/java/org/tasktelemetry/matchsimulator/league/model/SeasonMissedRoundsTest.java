package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class SeasonMissedRoundsTest {

    private static final String USER_TEAM = "a1";
    private static final PlayerKey ABSENT = new PlayerKey(USER_TEAM, "a1 defender");
    private static final PlayerKey AVAILABLE = new PlayerKey(USER_TEAM, "a1 forward");
    private static final PlayerKey RIVAL = new PlayerKey("a2", "a2 defender");

    @Test
    void aSeasonBeginsWithoutMissedRounds() {
        League league = league(USER_TEAM);

        assertThat(new Season(league).missedRounds()).isEqualTo(MissedRoundsLedger.EMPTY);
        assertThat(Season.started(league).missedRounds()).isEqualTo(MissedRoundsLedger.EMPTY);
    }

    @Test
    void anAbsentPlayerOfTheUserTeamMissingTwoRoundsCountsTwo() {
        Season season = seasonWithUserAbsentUntil(3);
        Absences carried = season.absences();

        List<MatchResult> round1 = resultsOfRound(season, 1);
        season.closeRound(round1, carried);
        List<MatchResult> round2 = resultsOfRound(season, 2);
        season.closeRound(round2, carried);

        MissedRoundsLedger missed = season.missedRounds();
        assertThat(missed.roundsMissedBy(ABSENT)).isEqualTo(2);
        assertThat(missed.roundsMissedBy(AVAILABLE)).isZero();
    }

    @Test
    void anAbsenceThatEndsStopsCounting() {
        Season season = seasonWithUserAbsentUntil(2);
        Absences carried = season.absences();

        List<MatchResult> round1 = resultsOfRound(season, 1);
        season.closeRound(round1, carried);
        List<MatchResult> round2 = resultsOfRound(season, 2);
        season.closeRound(round2, Absences.none());
        List<MatchResult> round3 = resultsOfRound(season, 3);
        season.closeRound(round3, Absences.none());

        assertThat(season.missedRounds().roundsMissedBy(ABSENT)).isEqualTo(1);
    }

    @Test
    void theAbsencesCountedAreThoseInForceInTheClosingRoundNotTheNewOnes() {
        Season season = new Season(league(USER_TEAM));
        Absences newAbsences = Absences.none().with(USER_TEAM, ABSENT.playerName(), absentUntil(5));

        List<MatchResult> round1 = resultsOfRound(season, 1);
        season.closeRound(round1, newAbsences);

        assertThat(season.missedRounds().entries()).isEmpty();
        List<MatchResult> round2 = resultsOfRound(season, 2);
        season.closeRound(round2, Absences.none());
        assertThat(season.missedRounds().roundsMissedBy(ABSENT)).isEqualTo(1);
    }

    @Test
    void anInjuryOfTwoRoundsCreatedWhenARoundClosesCountsExactlyTwo() {
        Season season = new Season(league(USER_TEAM));
        Absences twoRoundsInjury = Absences.none().with(USER_TEAM, ABSENT.playerName(), absentUntil(4));

        List<MatchResult> round1 = resultsOfRound(season, 1);
        season.closeRound(round1, twoRoundsInjury);
        List<MatchResult> round2 = resultsOfRound(season, 2);
        season.closeRound(round2, twoRoundsInjury);
        List<MatchResult> round3 = resultsOfRound(season, 3);
        season.closeRound(round3, Absences.none());

        assertThat(season.missedRounds().roundsMissedBy(ABSENT)).isEqualTo(2);
    }

    @Test
    void anAbsentPlayerOfAnotherTeamIsNotCounted() {
        League league = league(USER_TEAM);
        Absences absences = Absences.none()
                .with(RIVAL.teamName(), RIVAL.playerName(), absentUntil(3));
        Season season = new Season(league, List.of(), absences);

        List<MatchResult> round1 = resultsOfRound(season, 1);
        season.closeRound(round1, Absences.none());

        assertThat(season.missedRounds().entries()).isEmpty();
    }

    @Test
    void withoutAUserTeamNobodyIsCounted() {
        League league = league(null);
        Absences absences = Absences.none().with(USER_TEAM, ABSENT.playerName(), absentUntil(3));
        Season season = new Season(league, List.of(), absences);

        List<MatchResult> round1 = resultsOfRound(season, 1);
        season.closeRound(round1, Absences.none());

        assertThat(season.missedRounds()).isEqualTo(MissedRoundsLedger.EMPTY);
    }

    @Test
    void cupTurnsDoNotCountAsMissedRounds() {
        Season season = Season.started(league(USER_TEAM));
        Absences absences = Absences.none().with(USER_TEAM, ABSENT.playerName(), absentUntil(5));
        List<MatchResult> firstRound = resultsOfRound(season, 1);
        season.closeRound(firstRound, absences);
        CupTurnResult firstTurn = homeWinsFirstTurn(season);

        season.closeCupTurn(firstTurn);

        assertThat(season.missedRounds().entries()).isEmpty();
        List<MatchResult> secondRound = resultsOfRound(season, 2);
        season.closeRound(secondRound, absences);
        assertThat(season.missedRounds().roundsMissedBy(ABSENT)).isEqualTo(1);
    }

    @Test
    void missedRoundsOfTheUserRosterWithinTheClosedRoundsAreRecorded() {
        Season season = seasonWithUserAbsentUntil(3);
        List<MatchResult> round1 = resultsOfRound(season, 1);
        season.closeRound(round1, Absences.none());
        MissedRoundsLedger ledger = MissedRoundsLedger.of(Map.of(ABSENT, 1));

        season.recordMissedRounds(ledger);

        assertThat(season.missedRounds()).isEqualTo(ledger);
    }

    @Test
    void missedRoundsBeyondTheClosedRoundsAreRefused() {
        Season season = new Season(league(USER_TEAM));
        List<MatchResult> round1 = resultsOfRound(season, 1);
        season.closeRound(round1);
        MissedRoundsLedger tooMany = MissedRoundsLedger.of(Map.of(ABSENT, 2));

        assertThatThrownBy(() -> season.recordMissedRounds(tooMany))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not exceed the closed rounds");
        assertThat(season.missedRounds().entries()).isEmpty();
    }

    @Test
    void missedRoundsOfAPlayerOutsideTheUserRosterAreRefused() {
        Season season = new Season(league(USER_TEAM));
        List<MatchResult> round1 = resultsOfRound(season, 1);
        season.closeRound(round1);
        Map<PlayerKey, Integer> unknownPlayer = new LinkedHashMap<>();
        unknownPlayer.put(new PlayerKey(USER_TEAM, "nobody"), 1);
        MissedRoundsLedger ofAStranger = MissedRoundsLedger.of(unknownPlayer);
        MissedRoundsLedger ofARival = MissedRoundsLedger.of(Map.of(RIVAL, 1));

        assertThatThrownBy(() -> season.recordMissedRounds(ofAStranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in the roster of a1");
        assertThatThrownBy(() -> season.recordMissedRounds(ofARival))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in the roster of the user team");
    }

    @Test
    void twoSeasonsDoNotShareTheMissedRounds() {
        Season recording = seasonWithUserAbsentUntil(3);
        Season other = seasonWithUserAbsentUntil(3);

        List<MatchResult> round1 = resultsOfRound(recording, 1);
        recording.closeRound(round1, Absences.none());

        assertThat(recording.missedRounds().entries()).hasSize(1);
        assertThat(other.missedRounds().entries()).isEmpty();
    }

    private static Season seasonWithUserAbsentUntil(int returnRound) {
        Absences absences = Absences.none().with(USER_TEAM, ABSENT.playerName(), absentUntil(returnRound));
        return new Season(league(USER_TEAM), List.of(), absences);
    }

    private static Absence absentUntil(int returnRound) {
        return new Absence(AbsenceCause.INJURED, returnRound);
    }

    private static CupTurnResult homeWinsFirstTurn(Season season) {
        List<String> teams = season.cupSurvivors();
        List<CupTie> ties = new ArrayList<>();
        for (int index = 0; index < teams.size(); index += 2) {
            String home = teams.get(index);
            String away = teams.get(index + 1);
            ties.add(new CupTie(home, away, 1, 0, 0, 0, home, CupDecision.FULL_TIME));
        }
        List<String> noByes = List.of();
        return new CupTurnResult(1, ties, noByes);
    }

    private static List<MatchResult> resultsOfRound(Season season, int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : season.league().groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }

    private static League league(String userTeam) {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), userTeam);
    }
}
