package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchFormat;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

class UserMatchPlannerTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int ROUNDS_OF_A_GROUP_OF_FOUR = 6;

    private final UserMatchPlanner planner = UserMatchPlanner.standard();
    private final MatchSeedDeriver seedDeriver = new MatchSeedDeriver();

    @Test
    void theFirstMatchIsTheFixtureOfTheFirstRoundWithTheUserAtHome() {
        League league = league("Rossi");
        Season season = new Season(league);
        rememberAPlayableLineup(season);

        Optional<UserMatch> match = planner.nextUserMatch(season);

        assertThat(match).isPresent();
        assertThat(match.get().round()).isEqualTo(1);
        assertThat(match.get().home()).isEqualTo(league.teamNamed("Rossi").squad());
        assertThat(match.get().away()).isEqualTo(league.teamNamed("Verdi").squad());
        assertThat(match.get().userSide()).isEqualTo(MatchSide.HOME);
    }

    @Test
    void theUserSideIsAwayWhenTheCalendarPutsTheUserAway() {
        League league = league("Rossi");
        Season season = new Season(league);
        closeRoundsWithDraws(season, 3);
        rememberAPlayableLineup(season);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        assertThat(match.round()).isEqualTo(4);
        assertThat(match.home()).isEqualTo(league.teamNamed("Verdi").squad());
        assertThat(match.away()).isEqualTo(league.teamNamed("Rossi").squad());
        assertThat(match.userSide()).isEqualTo(MatchSide.AWAY);
    }

    @Test
    void theSeedIsTheOneDerivedFromTheLeagueSeedTheRoundAndTheFixture() {
        League league = league("Rossi");
        Season season = new Season(league);
        closeRoundsWithDraws(season, 3);
        rememberAPlayableLineup(season);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        long expected = seedDeriver.seedOf(LEAGUE_SEED, 4, new Fixture("Verdi", "Rossi"));
        assertThat(match.seed()).isEqualTo(expected);
    }

    @Test
    void theSameSeasonGivesTheSameMatchEveryTime() {
        Season season = new Season(league("Rossi"));
        rememberAPlayableLineup(season);

        UserMatch first = planner.nextUserMatch(season).orElseThrow();
        UserMatch second = planner.nextUserMatch(season).orElseThrow();
        UserMatch fromAnotherPlanner = UserMatchPlanner.standard().nextUserMatch(season).orElseThrow();

        assertThat(second).isEqualTo(first);
        assertThat(fromAnotherPlanner).isEqualTo(first);
    }

    @Test
    void aClosedRoundMovesTheMatchToTheNextRoundWithAnotherSeed() {
        Season season = new Season(league("Rossi"));
        rememberAPlayableLineup(season);
        UserMatch first = planner.nextUserMatch(season).orElseThrow();
        closeRoundsWithDraws(season, 1);

        UserMatch second = planner.nextUserMatch(season).orElseThrow();

        assertThat(second.round()).isEqualTo(2);
        assertThat(second.seed()).isNotEqualTo(first.seed());
    }

    @Test
    void thereIsNoMatchWhenTheSeasonIsOver() {
        Season season = new Season(league("Rossi"));
        closeRoundsWithDraws(season, ROUNDS_OF_A_GROUP_OF_FOUR);

        assertThat(planner.nextUserMatch(season)).isEmpty();
    }

    @Test
    void thereIsNoMatchWhenTheLeagueHasNoUserTeam() {
        Season season = new Season(league(null));

        assertThat(planner.nextUserMatch(season)).isEmpty();
    }

    @Test
    void planningDoesNotChangeTheSeason() {
        Season season = new Season(league("Rossi"));
        closeRoundsWithDraws(season, 2);
        List<List<MatchResult>> before = season.closedResults();

        planner.nextUserMatch(season);

        assertThat(season.closedResults()).isEqualTo(before);
        assertThat(season.closedRoundCount()).isEqualTo(2);
        assertThat(season.nextRound()).isEqualTo(3);
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> planner.nextUserMatch(null));
        assertThatNullPointerException().isThrownBy(() -> planner.userLineupReady(null));
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatchPlanner(null, FixtureSidesAssembler.standard()))
                .withMessageContaining("seed deriver");
        assertThatNullPointerException()
                .isThrownBy(() -> new UserMatchPlanner(seedDeriver, null))
                .withMessageContaining("sides assembler");
    }

    @Test
    void withEveryoneAvailableTheSelectionsAreFreeOfUnavailablePlayersAndThereAreNoPrimavera() {
        Season season = new Season(league("Rossi"));
        rememberAPlayableLineup(season);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        assertThat(match.homeSelection().unavailable()).isEmpty();
        assertThat(match.awaySelection()).isEqualTo(SideSelection.of(List.of()));
        assertThat(match.youth()).isEmpty();
    }

    @Test
    void theUnavailablePlayersOfTheTwoSidesAreInTheirSelectionsAndTheSquadsGetThePrimavera() {
        League league = league("Rossi");
        Squad rossi = league.teamNamed("Rossi").squad();
        Squad verdi = league.teamNamed("Verdi").squad();
        Absences absences = absentUntilTheEnd(Absences.none(), league.teamNamed("Rossi"), 1, 3, 3, 2);
        absences = absentUntilTheEnd(absences, league.teamNamed("Verdi"), 0, 1, 0, 0);
        Season season = new Season(league, List.of(), absences);
        rememberAPlayableLineup(season);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        assertThat(match.homeSelection().unavailable()).hasSize(9);
        assertThat(match.awaySelection().unavailable()).hasSize(1);
        assertThat(match.youth()).hasSize(6);
        assertThat(match.home().players()).hasSize(rossi.players().size() + 6);
        assertThat(match.home().players()).endsWith(match.youth().toArray(new Player[0]));
        assertThat(match.away()).isEqualTo(verdi);
    }

    @Test
    void thePrimaveraOfTheMatchAreTheSameEveryTimeItIsPlanned() {
        League league = league("Rossi");
        Squad rossi = league.teamNamed("Rossi").squad();
        Absences absences = absentUntilTheEnd(Absences.none(), league.teamNamed("Rossi"), 1, 3, 3, 2);
        Season season = new Season(league, List.of(), absences);
        rememberAPlayableLineup(season);

        UserMatch first = planner.nextUserMatch(season).orElseThrow();
        UserMatch second = UserMatchPlanner.standard().nextUserMatch(season).orElseThrow();

        assertThat(second.youth()).isEqualTo(first.youth());
        assertThat(second).isEqualTo(first);
    }

    @Test
    void theRememberedLineupIsInTheSelectionOfTheUserSideWhenItIsReady() {
        League league = league("Rossi");
        Season season = new Season(league);
        LineupDraft draft = RememberedLineups.completeFourFourTwo(league.teamNamed("Rossi").squad());
        season.confirmUserLineup(draft, List.of());

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        assertThat(match.userSelection().humanLineup()).contains(draft);
        assertThat(match.awaySelection().humanLineup()).isEmpty();
        assertThat(planner.userLineupReady(season)).isTrue();
    }

    @Test
    void theLineupIsNotReadyWithoutARememberedOneOrWhenAStarterIsUnavailable() {
        League league = league("Rossi");
        Squad rossi = league.teamNamed("Rossi").squad();
        LineupDraft draft = RememberedLineups.completeFourFourTwo(rossi);
        Season withoutLineup = new Season(league);
        Player starter = RosterSquads.player(rossi, Role.DEFENDER, 1);
        PlayerId starterId = league.idOf("Rossi", starter.name());
        Absences starterAbsent = Absences.none().with(starterId, new Absence(AbsenceCause.INJURED, 99));
        Season withUnavailableStarter = new Season(league, List.of(), starterAbsent);
        withUnavailableStarter.confirmUserLineup(draft, List.of());

        assertThat(planner.userLineupReady(withoutLineup)).isFalse();
        assertThat(planner.userLineupReady(withUnavailableStarter)).isFalse();
    }

    @Test
    void thereIsNoMatchToPlayAndNoPlayerIsReplacedWhenTheRememberedLineupHasAnUnavailableStarter() {
        League league = league("Rossi");
        Squad rossi = league.teamNamed("Rossi").squad();
        Player starter = RosterSquads.player(rossi, Role.DEFENDER, 1);
        PlayerId starterId = league.idOf("Rossi", starter.name());
        Absences starterAbsent = Absences.none().with(starterId, new Absence(AbsenceCause.INJURED, 99));
        Season withUnavailableStarter = new Season(league, List.of(), starterAbsent);
        withUnavailableStarter.confirmUserLineup(RememberedLineups.completeFourFourTwo(rossi), List.of());
        Season withoutLineup = new Season(league);

        assertThat(planner.nextUserMatch(withUnavailableStarter)).isEmpty();
        assertThat(planner.nextUserMatch(withoutLineup)).isEmpty();
    }

    @Test
    void theLineupIsNotReadyWhenThereIsNoUserMatch() {
        Season withoutUserTeam = new Season(league(null));
        Season over = new Season(league("Rossi"));
        closeRoundsWithDraws(over, ROUNDS_OF_A_GROUP_OF_FOUR);

        assertThat(planner.userLineupReady(withoutUserTeam)).isFalse();
        assertThat(planner.userLineupReady(over)).isFalse();
    }

    @Test
    void withAWaitingTurnTheMatchIsTheCupTieOfTheUserDrawnForTheTurn() {
        League league = league("Rossi");
        Season season = seasonWithTheFirstTurnWaiting(league, Absences.none());
        rememberAPlayableLineup(season);
        CupDraw draw = CupDrawer.standard().draw(LEAGUE_SEED, 1, season.cupSurvivors());
        int tieIndex = draw.tieIndexOf("Rossi").orElseThrow();
        Fixture tie = draw.ties().get(tieIndex);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        assertThat(match.competition()).isEqualTo(MatchCompetition.CUP);
        assertThat(match.format()).isEqualTo(MatchFormat.KNOCKOUT);
        assertThat(match.round()).isEqualTo(1);
        assertThat(match.home().name()).isEqualTo(tie.home());
        assertThat(match.away().name()).isEqualTo(tie.away());
        assertThat(match.seed()).isEqualTo(seedDeriver.cupSeedOf(LEAGUE_SEED, 1, tieIndex));
        MatchSide expectedSide = tie.home().equals("Rossi") ? MatchSide.HOME : MatchSide.AWAY;
        assertThat(match.userSide()).isEqualTo(expectedSide);
        assertThat(planner.userLineupReady(season)).isTrue();
    }

    @Test
    void theCupMatchIsTheSameEveryTimeItIsPlanned() {
        Season season = seasonWithTheFirstTurnWaiting(league("Rossi"), Absences.none());
        rememberAPlayableLineup(season);

        UserMatch first = planner.nextUserMatch(season).orElseThrow();
        UserMatch second = UserMatchPlanner.standard().nextUserMatch(season).orElseThrow();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void thePlayersAbsentInTheNextRoundAreNotFieldedInTheCupMatch() {
        League league = league("Rossi");
        Squad rossi = league.teamNamed("Rossi").squad();
        Absences absences = absentUntilTheEnd(Absences.none(), league.teamNamed("Rossi"), 0, 1, 0, 0);
        Season season = seasonWithTheFirstTurnWaiting(league, absences);
        rememberAPlayableLineup(season);
        Player absent = RosterSquads.player(rossi, Role.DEFENDER, 1);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        assertThat(match.userSelection().unavailable()).containsExactly(absent);
    }

    @Test
    void withAWaitingTurnThereIsNoCupMatchToPlayWithoutARememberedLineup() {
        Season season = seasonWithTheFirstTurnWaiting(league("Rossi"), Absences.none());

        assertThat(planner.nextUserMatch(season)).isEmpty();
        assertThat(planner.userLineupReady(season)).isFalse();
    }

    @Test
    void whenTheUserIsOutOfTheWaitingTurnTheMatchIsTheNextLeagueFixture() {
        League league = league("Rossi");
        Season season = seasonWithTheUserEliminatedAndTheFinalWaiting(league);
        rememberAPlayableLineup(season);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        assertThat(season.pendingCupTurn()).isPresent();
        assertThat(match.competition()).isEqualTo(MatchCompetition.LEAGUE);
        assertThat(match.round()).isEqualTo(6);
    }

    @Test
    void aCupWithNoWaitingTurnLeavesTheLeagueMatchAsItIs() {
        League league = league("Rossi");
        Season season = Season.started(league);
        closeRoundsWithDraws(season, 1);
        rememberAPlayableLineup(season);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(match.competition()).isEqualTo(MatchCompetition.LEAGUE);
        assertThat(match.round()).isEqualTo(2);
    }

    private Season seasonWithTheFirstTurnWaiting(League league, Absences absences) {
        Cup cup = Cup.scheduled(CupSchedule.spreadOver(4, ROUNDS_OF_A_GROUP_OF_FOUR));
        return new Season(league, drawnRounds(league, 2), absences, cup);
    }

    private Season seasonWithTheUserEliminatedAndTheFinalWaiting(League league) {
        Season notStarted = Season.started(league);
        CupDraw draw = CupDrawer.standard().draw(LEAGUE_SEED, 1, notStarted.cupSurvivors());
        List<CupTie> ties = draw.ties().stream()
                .map(fixture -> tieWonAgainstTheUser(fixture, "Rossi"))
                .toList();
        CupTurnResult firstTurn = new CupTurnResult(1, ties, draw.byes());
        Cup cup = Cup.scheduled(CupSchedule.spreadOver(4, ROUNDS_OF_A_GROUP_OF_FOUR)).withClosedTurn(firstTurn);
        return new Season(league, drawnRounds(league, 5), Absences.none(), cup);
    }

    private static CupTie tieWonAgainstTheUser(Fixture fixture, String userTeam) {
        if (fixture.home().equals(userTeam)) {
            return new CupTie(fixture.home(), fixture.away(), 0, 1, 0, 0, fixture.away(), CupDecision.FULL_TIME);
        }
        return new CupTie(fixture.home(), fixture.away(), 1, 0, 0, 0, fixture.home(), CupDecision.FULL_TIME);
    }

    private static List<List<MatchResult>> drawnRounds(League league, int roundCount) {
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= roundCount; round++) {
            rounds.add(drawsOfRound(league, round));
        }
        return rounds;
    }

    private static List<MatchResult> drawsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }

    private void rememberAPlayableLineup(Season season) {
        Fixture fixture = season.userFixtureOfNextRound().orElseThrow();
        int round = season.nextRound();
        long seed = seedDeriver.seedOf(season.league().seed(), round, fixture);
        FixtureSides sides = FixtureSidesAssembler.standard().assemble(season, round, seed, fixture);
        boolean userAtHome = fixture.home().equals(season.league().userTeamName());
        FixtureSide userSide = userAtHome ? sides.home() : sides.away();
        List<Player> unavailable = userSide.matchSquad().unavailable();
        LineupDraft draft = RememberedLineups.ofThePlayersAvailableIn(userSide.squad(), unavailable);
        season.confirmUserLineup(draft, userSide.youth());
    }

    private static Absences absentUntilTheEnd(
            Absences current, LeagueTeam team, int goalkeepers, int defenders, int midfielders, int forwards) {
        Squad roster = team.squad();
        List<Player> absent = new ArrayList<>();
        absent.addAll(firstOf(roster, Role.GOALKEEPER, goalkeepers));
        absent.addAll(firstOf(roster, Role.DEFENDER, defenders));
        absent.addAll(firstOf(roster, Role.MIDFIELDER, midfielders));
        absent.addAll(firstOf(roster, Role.FORWARD, forwards));
        Absence absence = new Absence(AbsenceCause.INJURED, 99);
        Absences updated = current;
        for (Player player : absent) {
            updated = updated.with(team.idOf(player.name()), absence);
        }
        return updated;
    }

    private static List<Player> firstOf(Squad roster, Role role, int count) {
        return roster.players().stream()
                .filter(player -> player.role() == role)
                .limit(count)
                .toList();
    }

    private static League league(String userTeamName) {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, "Rossi", "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), userTeamName);
    }

    private static void closeRoundsWithDraws(Season season, int roundCount) {
        for (int closed = 0; closed < roundCount; closed++) {
            closeNextRoundWithDraws(season);
        }
    }

    private static void closeNextRoundWithDraws(Season season) {
        int round = season.nextRound();
        List<MatchResult> results = season.league().groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
        season.closeRound(results);
    }
}
