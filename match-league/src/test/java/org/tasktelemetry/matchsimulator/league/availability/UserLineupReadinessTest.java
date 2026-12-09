package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;

class UserLineupReadinessTest {

    private static final int REQUIRED_RESERVES = 4;

    private final UserLineupReadiness readiness = new UserLineupReadiness();
    private final Season season = seasonOfTheUser();
    private final Squad roster = season.league().teamNamed("a1").squad();
    private final Player starterDefender = RosterSquads.player(roster, Role.DEFENDER, 1);
    private final Player reserveDefender = RosterSquads.player(roster, Role.DEFENDER, 5);

    @Test
    void withoutARememberedLineupTheUserIsNotReady() {
        MatchSquad matchSquad = MatchSquad.of(roster);

        assertThat(readiness.isReady(season, matchSquad)).isFalse();
        assertThat(readiness.playableLineupOf(season, matchSquad)).isEmpty();
    }

    @Test
    void aCompleteRememberedLineupWithEveryoneAvailableIsReady() {
        season.confirmUserLineup(completeDraft(roster), List.of());

        assertThat(readiness.isReady(season, MatchSquad.of(roster))).isTrue();
    }

    @Test
    void anUnavailableStarterLosesTheLetterAndTheLineupIsNotReady() {
        season.confirmUserLineup(completeDraft(roster), List.of());
        MatchSquad matchSquad = new MatchSquad(roster, List.of(starterDefender), List.of());

        LineupDraft playable = readiness.playableLineupOf(season, matchSquad).orElseThrow();

        assertThat(playable.letterOf(starterDefender)).isEmpty();
        assertThat(playable.assignedOf(LineupLetter.DEFENDER)).isEqualTo(3);
        assertThat(readiness.isReady(season, matchSquad)).isFalse();
    }

    @Test
    void anUnavailableReserveMakesTheLineupNotReadyUntilAnotherPlayerTakesTheLetter() {
        season.confirmUserLineup(completeDraft(roster), List.of());
        MatchSquad matchSquad = new MatchSquad(roster, List.of(reserveDefender), List.of());
        Player replacement = RosterSquads.player(roster, Role.MIDFIELDER, 6);

        LineupDraft playable = readiness.playableLineupOf(season, matchSquad).orElseThrow();

        assertThat(playable.letterOf(reserveDefender)).isEmpty();
        assertThat(playable.assignedOf(LineupLetter.RESERVE)).isEqualTo(REQUIRED_RESERVES - 1);
        assertThat(readiness.isReady(season, matchSquad)).isFalse();
        season.confirmUserLineup(playable.withLetter(replacement, LineupLetter.RESERVE), List.of());
        assertThat(readiness.isReady(season, matchSquad)).isTrue();
    }

    @Test
    void aRememberedLineupWithFewerReservesThanRequiredIsNotReadyAndKeepsItsLetters() {
        LineupDraft oneReserveShort = completeDraft(roster).withoutLetter(reserveDefender);
        Season withOldLineup = new Season(season.league(), List.of(), Absences.none(), oneReserveShort);
        MatchSquad matchSquad = MatchSquad.of(roster);

        LineupDraft playable = readiness.playableLineupOf(withOldLineup, matchSquad).orElseThrow();

        assertThat(readiness.isReady(withOldLineup, matchSquad)).isFalse();
        assertThat(playable).isEqualTo(oneReserveShort);
    }

    @Test
    void aLetterOfAPlayerWhoIsNotInTheMatchSquadIsLeftOut() {
        season.confirmUserLineup(completeDraft(roster), List.of());
        List<Player> withoutTheStarter = roster.players().stream()
                .filter(player -> !player.equals(starterDefender))
                .toList();
        Squad squadWithoutTheStarter = new Squad(roster.name(), roster.coach(), withoutTheStarter);
        MatchSquad matchSquad = MatchSquad.of(squadWithoutTheStarter);

        assertThat(readiness.playableLineupOf(season, matchSquad).orElseThrow().letterOf(starterDefender)).isEmpty();
        assertThat(readiness.isReady(season, matchSquad)).isFalse();
    }

    @Test
    void theUserIsReadyAgainOnceTheLineupGivesTheLetterToAPrimavera() {
        Player primavera = RosterSquads.outsider("Primavera 9.1", Role.DEFENDER);
        Squad squadWithYouth = RosterSquads.withPlayers(roster, primavera);
        MatchSquad matchSquad = new MatchSquad(squadWithYouth, List.of(starterDefender), List.of(primavera));
        LineupDraft withPrimavera = completeDraft(roster)
                .withoutLetter(starterDefender)
                .withLetter(primavera, LineupLetter.DEFENDER);

        season.confirmUserLineup(withPrimavera, List.of(primavera));

        assertThat(readiness.isReady(season, matchSquad)).isTrue();
    }

    @Test
    void nullArgumentsAreRejected() {
        MatchSquad matchSquad = MatchSquad.of(roster);

        assertThatNullPointerException().isThrownBy(() -> readiness.isReady(null, matchSquad))
                .withMessageContaining("season");
        assertThatNullPointerException().isThrownBy(() -> readiness.isReady(season, null))
                .withMessageContaining("match squad");
    }

    private Season seasonOfTheUser() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        League league = new League(7L, List.of(group), "a1");
        return new Season(league);
    }

    private LineupDraft completeDraft(Squad squad) {
        Formation fourFourTwo = new Formation(4, 4, 2, 0);
        LineupDraft draft = LineupDraft.empty(fourFourTwo, REQUIRED_RESERVES)
                .withLetter(RosterSquads.player(squad, Role.GOALKEEPER, 1), LineupLetter.GOALKEEPER);
        draft = withLetters(draft, squad, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        draft = withLetters(draft, squad, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        draft = withLetters(draft, squad, Role.FORWARD, 2, LineupLetter.FORWARD);
        return RosterSquads.withReserves(draft, squad, REQUIRED_RESERVES);
    }

    private LineupDraft withLetters(LineupDraft draft, Squad squad, Role role, int count, LineupLetter letter) {
        LineupDraft updated = draft;
        for (int number = 1; number <= count; number++) {
            updated = updated.withLetter(RosterSquads.player(squad, role, number), letter);
        }
        return updated;
    }
}
