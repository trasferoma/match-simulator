package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;

class SeasonTest {

    private static final int ROUND_COUNT = 6;
    private static final int REQUIRED_RESERVES = 4;
    private static final Formation FOUR_FOUR_TWO = new Formation(4, 4, 2, 0);

    @Test
    void aNewSeasonHasNoClosedRound() {
        Season season = new Season(league());

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.nextRound()).isEqualTo(1);
        assertThat(season.isOver()).isFalse();
        assertThat(season.closedResults()).isEmpty();
        assertThat(season.league()).isEqualTo(league());
    }

    @Test
    void aSeasonWithoutTheCupNeverHasAPendingTurnAndEndsWithTheLastRound() {
        Season season = new Season(league());

        for (int round = 1; round <= ROUND_COUNT; round++) {
            assertThat(season.pendingCupTurn()).isEmpty();
            assertThat(season.isOver()).isFalse();
            season.closeRound(resultsOfRound(round));
        }

        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.isOver()).isTrue();
        assertThat(season.cup()).isEqualTo(Cup.none());
    }

    @Test
    void closingARoundAdvancesTheSeason() {
        Season season = new Season(league());

        season.closeRound(resultsOfRound(1));

        assertThat(season.closedRoundCount()).isEqualTo(1);
        assertThat(season.nextRound()).isEqualTo(2);
        assertThat(season.closedResults()).containsExactly(resultsOfRound(1));
    }

    @Test
    void theSeasonIsOverWhenEveryRoundIsClosed() {
        Season season = new Season(league());

        closeAllRounds(season);

        assertThat(season.isOver()).isTrue();
        assertThat(season.closedRoundCount()).isEqualTo(ROUND_COUNT);
    }

    @Test
    void resultsAreKeptByGroupThenByCalendarOrderWhateverTheOrderGiven() {
        Season season = new Season(league());
        List<MatchResult> reversed = new ArrayList<>(resultsOfRound(1));
        Collections.reverse(reversed);

        season.closeRound(reversed);

        assertThat(season.closedResults().get(0)).isEqualTo(resultsOfRound(1));
    }

    @Test
    void aRoundMissingAResultIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());
        List<MatchResult> missingOne = new ArrayList<>(resultsOfRound(1));
        missingOne.remove(3);

        assertThatThrownBy(() -> season.closeRound(missingOne))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("round 1")
                .hasMessageContaining("b3");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
        season.closeRound(resultsOfRound(1));
        assertThat(season.closedRoundCount()).isEqualTo(1);
    }

    @Test
    void aRoundWithAnExtraResultIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());
        List<MatchResult> withExtra = new ArrayList<>(resultsOfRound(1));
        withExtra.add(new MatchResult(1, "a1", "a3", 1, 0));

        assertThatThrownBy(() -> season.closeRound(withExtra))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a1");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
    }

    @Test
    void aRoundWithADuplicatedResultIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());
        List<MatchResult> duplicated = new ArrayList<>(resultsOfRound(1));
        duplicated.set(1, duplicated.get(0));

        assertThatThrownBy(() -> season.closeRound(duplicated))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("more than one result");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
    }

    @Test
    void resultsOfAnotherRoundAreRejectedWithoutAnyEffect() {
        Season season = new Season(league());

        assertThatThrownBy(() -> season.closeRound(resultsOfRound(2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("round 1");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
    }

    @Test
    void aResultOfAFixtureNotInTheNextRoundIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());
        List<MatchResult> reversedFixture = new ArrayList<>(resultsOfRound(1));
        reversedFixture.set(0, new MatchResult(1, "a2", "a1", 0, 0));

        assertThatThrownBy(() -> season.closeRound(reversedFixture))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a2");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.closedResults()).isEmpty();
    }

    @Test
    void anEmptyListIsRejectedWithoutAnyEffect() {
        Season season = new Season(league());

        assertThatThrownBy(() -> season.closeRound(List.of()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void aFailedCloseAfterSomeRoundsLeavesThoseRoundsUntouched() {
        Season season = new Season(league());
        season.closeRound(resultsOfRound(1));
        List<List<MatchResult>> before = season.closedResults();

        assertThatThrownBy(() -> season.closeRound(resultsOfRound(1)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.closedResults()).isEqualTo(before);
        assertThat(season.nextRound()).isEqualTo(2);
    }

    @Test
    void nullResultsAndNullElementsAreRejected() {
        Season season = new Season(league());
        List<MatchResult> withNull = new ArrayList<>(resultsOfRound(1));
        withNull.set(0, null);

        assertThatNullPointerException().isThrownBy(() -> season.closeRound(null))
                .withMessage("round results must not be null");
        assertThatNullPointerException().isThrownBy(() -> season.closeRound(withNull))
                .withMessage("round results must not contain null");
        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void closingARoundOfAFinishedSeasonIsRefused() {
        Season season = new Season(league());
        closeAllRounds(season);

        assertThatThrownBy(() -> season.closeRound(resultsOfRound(1)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(season.closedRoundCount()).isEqualTo(ROUND_COUNT);
    }

    @Test
    void theNextRoundOfAFinishedSeasonIsRefused() {
        Season season = new Season(league());
        closeAllRounds(season);

        assertThatThrownBy(season::nextRound).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aSeasonBuiltWithClosedRoundsClosesThemInOrder() {
        Season season = new Season(league(), List.of(resultsOfRound(1), resultsOfRound(2)));

        assertThat(season.closedRoundCount()).isEqualTo(2);
        assertThat(season.nextRound()).isEqualTo(3);
        assertThat(season.closedResults()).containsExactly(resultsOfRound(1), resultsOfRound(2));
    }

    @Test
    void aSeasonBuiltWithRoundsOutOfOrderIsRejected() {
        List<List<MatchResult>> outOfOrder = List.of(resultsOfRound(2), resultsOfRound(1));

        assertThatThrownBy(() -> new Season(league(), outOfOrder))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("round 1");
    }

    @Test
    void aSeasonBuiltWithMoreRoundsThanTheCalendarIsRejected() {
        List<List<MatchResult>> tooMany = new ArrayList<>();
        for (int round = 1; round <= ROUND_COUNT; round++) {
            tooMany.add(resultsOfRound(round));
        }
        tooMany.add(resultsOfRound(1));

        assertThatThrownBy(() -> new Season(league(), tooMany))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aSeasonRejectsNullArguments() {
        assertThatNullPointerException().isThrownBy(() -> new Season(null))
                .withMessage("season league must not be null");
        assertThatNullPointerException().isThrownBy(() -> new Season(league(), null))
                .withMessage("season closed rounds must not be null");
    }

    @Test
    void closedResultsCannotBeUsedToChangeTheSeason() {
        Season season = new Season(league());
        season.closeRound(resultsOfRound(1));

        List<List<MatchResult>> exposed = season.closedResults();

        assertThatThrownBy(() -> exposed.add(resultsOfRound(2)))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> exposed.get(0).clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void thereIsNoUserFixtureWithoutAUserTeam() {
        Season season = new Season(league());

        assertThat(season.userFixtureOfNextRound()).isEmpty();
    }

    @Test
    void theUserFixtureIsTheOneOfTheNextRound() {
        Season season = new Season(league().withUserTeam("b3"));

        assertThat(season.userFixtureOfNextRound()).contains(new Fixture("b3", "b4"));
        season.closeRound(resultsOfRound(1));
        assertThat(season.userFixtureOfNextRound()).contains(new Fixture("b1", "b3"));
    }

    @Test
    void thereIsNoUserFixtureWhenTheSeasonIsOver() {
        Season season = new Season(league().withUserTeam("a1"));
        closeAllRounds(season);

        assertThat(season.userFixtureOfNextRound()).isEmpty();
    }

    @Test
    void resultsOfAGroupAreOnlyItsOwnInRoundOrder() {
        League league = league();
        Season season = new Season(league, List.of(resultsOfRound(1), resultsOfRound(2)));
        LeagueGroup second = league.groups().get(1);

        List<MatchResult> results = season.resultsOf(second);

        assertThat(results).extracting(MatchResult::round).containsExactly(1, 1, 2, 2);
        assertThat(results).extracting(MatchResult::home).containsExactly("b1", "b3", "b1", "b4");
    }

    @Test
    void aSeasonWithoutClosedRoundsHasNoResultsForAGroup() {
        League league = league();
        Season season = new Season(league);

        assertThat(season.resultsOf(league.groups().get(0))).isEmpty();
    }

    @Test
    void resultsOfAForeignGroupAreRefused() {
        Season season = new Season(league());
        LeagueGroup foreign = TestSquads.groupOfFour("Z", 1, "z1", "z2", "z3", "z4");

        assertThatThrownBy(() -> season.resultsOf(foreign))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("group is not part of the season league: Z-1");
    }

    @Test
    void aNewSeasonHasNoAbsencesAndNoRememberedLineup() {
        Season season = new Season(rosterLeague());

        assertThat(season.absences()).isEqualTo(Absences.none());
        assertThat(season.userLineup()).isEmpty();
    }

    @Test
    void closingARoundWithAbsencesReplacesTheRegister() {
        League league = rosterLeague();
        Season season = new Season(league);
        Absences first = absencesOf(league, "a2", "a2 DEFENDER 1", 4);
        Absences second = absencesOf(league, "a3", "a3 FORWARD 1", 5);

        season.closeRound(resultsOfRoundIn(league, 1), first);
        assertThat(season.absences()).isEqualTo(first);
        season.closeRound(resultsOfRoundIn(league, 2), second);

        assertThat(season.absences()).isEqualTo(second);
        assertThat(season.closedRoundCount()).isEqualTo(2);
    }

    @Test
    void closingARoundWithoutAbsencesEmptiesTheRegister() {
        League league = rosterLeague();
        Season season = new Season(league);
        season.closeRound(resultsOfRoundIn(league, 1), absencesOf(league, "a2", "a2 DEFENDER 1", 4));

        season.closeRound(resultsOfRoundIn(league, 2));

        assertThat(season.absences()).isEqualTo(Absences.none());
    }

    @Test
    void absencesOfAnUnknownPlayerAreRejectedWithoutAnyEffect() {
        League league = rosterLeague();
        Season season = new Season(league);
        PlayerId nobody = PlayerId.of(league.nextPlayerId() + 1);
        Absence injury = new Absence(AbsenceCause.INJURED, 4);

        assertThatThrownBy(() -> season.closeRound(resultsOfRoundIn(league, 1), Absences.none().with(nobody, injury)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown player")
                .hasMessageContaining(String.valueOf(nobody.value()));

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.absences()).isEqualTo(Absences.none());
    }

    @Test
    void anAbsenceThatEndsOnOrBeforeTheClosedRoundIsRejectedWithoutAnyEffect() {
        League league = rosterLeague();
        Season season = new Season(league);
        season.closeRound(resultsOfRoundIn(league, 1));
        Absences endingOnTheClosedRound = absencesOf(league, "a2", "a2 DEFENDER 1", 2);

        assertThatThrownBy(() -> season.closeRound(resultsOfRoundIn(league, 2), endingOnTheClosedRound))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(league.idOf("a2", "a2 DEFENDER 1").value()))
                .hasMessageContaining("returns in round 2");

        assertThat(season.closedRoundCount()).isEqualTo(1);
        assertThat(season.absences()).isEqualTo(Absences.none());
    }

    @Test
    void anAbsenceEndingTheRoundAfterTheClosedOneIsAccepted() {
        League league = rosterLeague();
        Season season = new Season(league);
        Absences endingNextRound = absencesOf(league, "a2", "a2 DEFENDER 1", 2);

        season.closeRound(resultsOfRoundIn(league, 1), endingNextRound);

        assertThat(season.absences()).isEqualTo(endingNextRound);
    }

    @Test
    void aFailedCloseKeepsTheRememberedLineupAndTheRegister() {
        League league = rosterLeague("a1");
        Season season = new Season(league);
        Absences kept = absencesOf(league, "a2", "a2 DEFENDER 1", 4);
        season.closeRound(resultsOfRoundIn(league, 1), kept);
        LineupDraft draft = completeDraftOf(league.teamNamed("a1").squad());
        season.confirmUserLineup(draft, List.of());

        assertThatThrownBy(() -> season.closeRound(resultsOfRoundIn(league, 1), Absences.none()))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.absences()).isEqualTo(kept);
        assertThat(season.userLineup()).contains(draft);
    }

    @Test
    void aSeasonBuiltWithAbsencesKeepsThem() {
        League league = rosterLeague();
        Absences absences = absencesOf(league, "a2", "a2 DEFENDER 1", 4);

        Season season = new Season(league, List.of(resultsOfRoundIn(league, 1)), absences);

        assertThat(season.absences()).isEqualTo(absences);
        assertThat(season.userLineup()).isEmpty();
    }

    @Test
    void aSeasonBuiltWithInvalidAbsencesIsRejected() {
        League league = rosterLeague();
        List<List<MatchResult>> oneRound = List.of(resultsOfRoundIn(league, 1));

        assertThatThrownBy(() -> new Season(league, oneRound, absencesOf(league, "a2", "a2 DEFENDER 1", 1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("returns in round 1");
        PlayerId nobody = PlayerId.of(league.nextPlayerId() + 1);
        Absences ofNobody = Absences.none().with(nobody, new Absence(AbsenceCause.INJURED, 4));
        assertThatThrownBy(() -> new Season(league, oneRound, ofNobody))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown player");
    }

    @Test
    void aSeasonBuiltWithARememberedLineupKeepsIt() {
        League league = rosterLeague("a1");
        LineupDraft draft = completeDraftOf(league.teamNamed("a1").squad());

        Season season = new Season(league, List.of(), Absences.none(), draft);

        assertThat(season.userLineup()).contains(draft);
    }

    @Test
    void aSeasonBuiltWithALineupOfPlayersOutsideTheUserRosterIsRejected() {
        League league = rosterLeague("a1");
        Squad other = league.teamNamed("a2").squad();
        LineupDraft foreign = LineupDraft.empty(FOUR_FOUR_TWO, REQUIRED_RESERVES)
                .withLetter(RosterSquads.player(other, Role.GOALKEEPER, 1), LineupLetter.GOALKEEPER);

        assertThatThrownBy(() -> new Season(league, List.of(), Absences.none(), foreign))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a2 GOALKEEPER 1");
    }

    @Test
    void aSeasonBuiltWithALineupButWithoutAUserTeamIsRejected() {
        League league = rosterLeague();
        LineupDraft draft = completeDraftOf(league.teamNamed("a1").squad());

        assertThatThrownBy(() -> new Season(league, List.of(), Absences.none(), draft))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no user team");
    }

    @Test
    void aSeasonRejectsNullAbsencesAndNullLineup() {
        League league = rosterLeague("a1");

        assertThatNullPointerException().isThrownBy(() -> new Season(league, List.of(), null))
                .withMessage("season absences must not be null");
        assertThatNullPointerException().isThrownBy(() -> new Season(league, List.of(), Absences.none(), (LineupDraft) null))
                .withMessage("season user lineup must not be null");
        assertThatNullPointerException().isThrownBy(() -> new Season(league).closeRound(List.of(), null))
                .withMessage("season absences must not be null");
    }

    @Test
    void aConfirmedLineupIsRemembered() {
        League league = rosterLeague("a1");
        Season season = new Season(league);
        LineupDraft draft = completeDraftOf(league.teamNamed("a1").squad());

        season.confirmUserLineup(draft, List.of());

        assertThat(season.userLineup()).contains(draft);
    }

    @Test
    void aLineupThatIsNotCompleteIsRefusedAndTheRememberedOneStays() {
        League league = rosterLeague("a1");
        Season season = new Season(league);
        LineupDraft complete = completeDraftOf(league.teamNamed("a1").squad());
        season.confirmUserLineup(complete, List.of());
        LineupDraft incomplete = complete.withoutLetter(RosterSquads.player(league.teamNamed("a1").squad(),
                Role.FORWARD, 1));

        assertThatThrownBy(() -> season.confirmUserLineup(incomplete, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("complete");

        assertThat(season.userLineup()).contains(complete);
    }

    @Test
    void aLineupWithFewerReservesThanRequiredIsRefused() {
        League league = rosterLeague("a1");
        Season season = new Season(league);
        Squad roster = league.teamNamed("a1").squad();
        LineupDraft oneReserveShort = completeDraftOf(roster)
                .withoutLetter(RosterSquads.player(roster, Role.DEFENDER, 5));

        assertThatThrownBy(() -> season.confirmUserLineup(oneReserveShort, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly 4 reserves");

        assertThat(season.userLineup()).isEmpty();
    }

    @Test
    void aLineupNeedsAUserTeam() {
        League league = rosterLeague();
        Season season = new Season(league);
        LineupDraft draft = completeDraftOf(league.teamNamed("a1").squad());

        assertThatThrownBy(() -> season.confirmUserLineup(draft, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no user team");
        assertThat(season.userLineup()).isEmpty();
    }

    @Test
    void aLineupWithAPlayerThatIsNeitherInTheRosterNorPrimaveraIsRefused() {
        League league = rosterLeague("a1");
        Season season = new Season(league);
        Player stranger = RosterSquads.outsider("Stranger", Role.DEFENDER);
        Squad roster = league.teamNamed("a1").squad();
        LineupDraft withStranger = completeDraftOf(roster)
                .withoutLetter(RosterSquads.player(roster, Role.DEFENDER, 5))
                .withLetter(stranger, LineupLetter.RESERVE);

        assertThatThrownBy(() -> season.confirmUserLineup(withStranger, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stranger");
        assertThat(season.userLineup()).isEmpty();
    }

    @Test
    void aLineupWithAGivenPrimaveraIsAccepted() {
        League league = rosterLeague("a1");
        Season season = new Season(league);
        Squad roster = league.teamNamed("a1").squad();
        Player primavera = RosterSquads.outsider("Primavera 3.1", Role.DEFENDER);
        LineupDraft withPrimavera = completeDraftOf(roster)
                .withoutLetter(RosterSquads.player(roster, Role.DEFENDER, 1))
                .withLetter(primavera, LineupLetter.DEFENDER);

        season.confirmUserLineup(withPrimavera, List.of(primavera));

        assertThat(season.userLineup()).contains(withPrimavera);
    }

    @Test
    void theLettersOfThePrimaveraAreForgottenWhenTheRoundCloses() {
        League league = rosterLeague("a1");
        Season season = new Season(league);
        Squad roster = league.teamNamed("a1").squad();
        Player replaced = RosterSquads.player(roster, Role.DEFENDER, 1);
        Player primavera = RosterSquads.outsider("Primavera 1.1", Role.DEFENDER);
        LineupDraft withPrimavera = completeDraftOf(roster)
                .withoutLetter(replaced)
                .withLetter(primavera, LineupLetter.DEFENDER);
        season.confirmUserLineup(withPrimavera, List.of(primavera));

        season.closeRound(resultsOfRoundIn(league, 1), Absences.none());

        LineupDraft remembered = season.userLineup().orElseThrow();
        assertThat(remembered.letterOf(primavera)).isEmpty();
        assertThat(remembered.assignedOf(LineupLetter.DEFENDER)).isEqualTo(3);
        assertThat(remembered.letters()).hasSize(withPrimavera.letters().size() - 1);
        assertThat(remembered.letterOf(RosterSquads.player(roster, Role.GOALKEEPER, 1)))
                .contains(LineupLetter.GOALKEEPER);
    }

    @Test
    void theLineupStaysTheSameWhenItHasNoPrimavera() {
        League league = rosterLeague("a1");
        Season season = new Season(league);
        LineupDraft draft = completeDraftOf(league.teamNamed("a1").squad());
        season.confirmUserLineup(draft, List.of());

        season.closeRound(resultsOfRoundIn(league, 1));

        assertThat(season.userLineup()).contains(draft);
    }

    @Test
    void closingTheRoundWithANewAbsenceOfALetteredPlayerKeepsEveryRememberedLetter() {
        League league = rosterLeague("a1");
        Season season = new Season(league);
        Squad roster = league.teamNamed("a1").squad();
        LineupDraft draft = completeDraftOf(roster);
        season.confirmUserLineup(draft, List.of());
        Player injuredStarter = RosterSquads.player(roster, Role.DEFENDER, 1);
        Absences absences = absencesOf(league, "a1", injuredStarter.name(), 3);

        season.closeRound(resultsOfRoundIn(league, 1), absences);

        assertThat(season.userLineup()).contains(draft);
    }

    @Test
    void confirmingALineupRejectsNullArguments() {
        Season season = new Season(rosterLeague("a1"));

        assertThatNullPointerException().isThrownBy(() -> season.confirmUserLineup(null, List.of()))
                .withMessage("lineup draft must not be null");
        assertThatNullPointerException().isThrownBy(() -> season.confirmUserLineup(
                LineupDraft.empty(FOUR_FOUR_TWO, REQUIRED_RESERVES), null))
                .withMessage("youth of the next match must not be null");
    }

    static Stream<Map<String, Integer>> incoherentExpectedPositions() {
        Map<String, Integer> withoutATeam = expectedPositionsOf(league());
        withoutATeam.remove("b3");
        Map<String, Integer> withAStranger = expectedPositionsOf(league());
        withAStranger.put("Nobody", 5);
        return Stream.of(withoutATeam, withAStranger);
    }

    @Test
    void aNewSeasonHasNoExpectedPositions() {
        Season season = new Season(league());

        assertThat(season.expectedPositions()).isEqualTo(ExpectedPositions.none());
    }

    @Test
    void theExpectedPositionsOfAllAndOnlyTheTeamsOfTheLeagueAreRecorded() {
        Season season = new Season(league());
        Map<String, Integer> positionByTeam = expectedPositionsOf(league());
        ExpectedPositions positions = new ExpectedPositions(positionByTeam);

        season.recordExpectedPositions(positions);

        assertThat(season.expectedPositions()).isEqualTo(positions);
    }

    @Test
    void theEmptyExpectedPositionsAreAccepted() {
        Season season = new Season(league());
        Map<String, Integer> positionByTeam = expectedPositionsOf(league());
        season.recordExpectedPositions(new ExpectedPositions(positionByTeam));

        season.recordExpectedPositions(ExpectedPositions.none());

        assertThat(season.expectedPositions().isEmpty()).isTrue();
    }

    @ParameterizedTest
    @MethodSource("incoherentExpectedPositions")
    void expectedPositionsThatMissOrAddATeamAreRefused(Map<String, Integer> incoherent) {
        Season season = new Season(league());
        ExpectedPositions positions = new ExpectedPositions(incoherent);

        assertThatThrownBy(() -> season.recordExpectedPositions(positions))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.expectedPositions()).isEqualTo(ExpectedPositions.none());
    }

    @Test
    void theExpectedPositionsStayTheSameAfterAMarketChange() {
        League league = league();
        Season season = Season.started(league);
        season.recordEconomy(openEconomyOf(league));
        Map<String, Integer> positionByTeam = expectedPositionsOf(league);
        ExpectedPositions positions = new ExpectedPositions(positionByTeam);
        season.recordExpectedPositions(positions);
        LeagueEconomy economy = openEconomyOf(league);
        TransferMarket market = TransferMarket.of(List.of(), List.of(), List.of());
        MarketChange change = new MarketChange(league, economy, market, SeasonNegotiations.none(),
                MissedRoundsLedger.EMPTY, List.of());

        season.recordMarketChange(change);

        assertThat(season.expectedPositions()).isEqualTo(positions);
    }

    private static Map<String, Integer> expectedPositionsOf(League league) {
        Map<String, Integer> positionByTeam = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            int position = 1;
            for (String teamName : group.teamNames()) {
                positionByTeam.put(teamName, position);
                position = position + 1;
            }
        }
        return positionByTeam;
    }

    private static LeagueEconomy openEconomyOf(League league) {
        Map<PlayerId, PlayerContract> contracts = new LinkedHashMap<>();
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                accounts.put(team.name(), new ClubAccount(ClubSize.MEDIUM, 1000, List.of()));
                for (PlayerId id : team.playerIds()) {
                    contracts.put(id, new PlayerContract(300, 2));
                }
            }
        }
        return LeagueEconomy.of(ContractBook.of(contracts), accounts);
    }

    private static League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }

    private List<MatchResult> resultsOfRound(int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league().groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }

    private void closeAllRounds(Season season) {
        for (int round = 1; round <= ROUND_COUNT; round++) {
            season.closeRound(resultsOfRound(round));
        }
    }

    private League rosterLeague() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        return new League(7L, List.of(group), null);
    }

    private League rosterLeague(String userTeam) {
        return rosterLeague().withUserTeam(userTeam);
    }

    private List<MatchResult> resultsOfRoundIn(League league, int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }

    private Absences absencesOf(League league, String teamName, String playerName, int returnRound) {
        Absence absence = new Absence(AbsenceCause.INJURED, returnRound);
        PlayerId id = league.idOf(teamName, playerName);
        return Absences.none().with(id, absence);
    }

    private LineupDraft completeDraftOf(Squad squad) {
        LineupDraft draft = LineupDraft.empty(FOUR_FOUR_TWO, REQUIRED_RESERVES)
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
