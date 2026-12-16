package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.NumberedTeams;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.generation.PrimaveraGenerator;
import org.tasktelemetry.matchsimulator.league.generation.PrimaveraProfile;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

class MatchSquadAssemblerTest {

    private static final StarScale LEAGUE_SCALE = new StarScale(35, 60);
    private static final long MATCH_SEED = 777L;
    private static final int ROUND = 9;

    private final MatchSquadAssembler assembler = new MatchSquadAssembler(
            new AvailabilityRules(),
            new PrimaveraGenerator(PrimaveraProfile.defaults(), LEAGUE_SCALE),
            new MatchSeedDeriver(),
            CoachConfig.defaults());

    @Test
    void withNineAvailablePlayersSixPrimaveraFillTheRolesThatMissThenTheBench() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 1, 2, 3, 3));
        assertThat(roster.players()).hasSize(18);

        MatchSquad matchSquad = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(matchSquad.unavailable()).hasSize(9);
        assertThat(matchSquad.youth()).extracting(Player::name).containsExactly("Primavera 9.1", "Primavera 9.2",
                "Primavera 9.3", "Primavera 9.4", "Primavera 9.5", "Primavera 9.6");
        assertThat(matchSquad.youth()).extracting(Player::role).containsExactly(Role.DEFENDER, Role.FORWARD,
                Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER);
    }

    @Test
    void theSquadIsTheRosterWithThePrimaveraAtTheTailKeepingNameAndCoach() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 1, 2, 3, 3));

        MatchSquad matchSquad = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        List<Player> expectedPlayers = new ArrayList<>(roster.players());
        expectedPlayers.addAll(matchSquad.youth());
        assertThat(matchSquad.squad().players()).isEqualTo(expectedPlayers);
        assertThat(matchSquad.squad().name()).isEqualTo("Alpha");
        assertThat(matchSquad.squad().coach()).isEqualTo(roster.coach());
    }

    @Test
    void theRosterItselfIsNeverChanged() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        List<Player> before = roster.players();
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 1, 2, 3, 3));

        assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(roster.players()).isEqualTo(before);
    }

    @Test
    void thePrimaveraHaveOneStarOnTheLeagueScale() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 1, 2, 3, 3));
        StarRater rater = new StarRater(LEAGUE_SCALE);

        MatchSquad matchSquad = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(matchSquad.youth()).allSatisfy(player -> assertThat(rater.starsOf(player)).isEqualTo(1));
    }

    @Test
    void theFormationWithTheFewestMissingRolesIsChosenNotTheFirstOfTheCatalog() {
        Squad roster = RosterSquads.squad("Alpha", 1, 4, 5, 0);
        LeagueTeam team = NumberedTeams.numbered(roster);

        MatchSquad matchSquad = assembler.assemble(team, Absences.none(), ROUND, MATCH_SEED);

        assertThat(matchSquad.youth()).extracting(Player::role).containsExactly(Role.FORWARD, Role.MIDFIELDER,
                Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER);
    }

    @Test
    void whenFormationsTieTheFirstOfTheCatalogDecides() {
        Squad roster = RosterSquads.squad("Alpha", 1, 4, 3, 1);
        LeagueTeam team = NumberedTeams.numbered(roster);

        MatchSquad matchSquad = assembler.assemble(team, Absences.none(), ROUND, MATCH_SEED);

        assertThat(matchSquad.youth()).extracting(Player::role).containsExactly(Role.DEFENDER, Role.FORWARD,
                Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER);
    }

    @Test
    void missingRolesAreTakenInTheOrderGoalkeeperDefendersMidfieldersForwards() {
        Squad roster = RosterSquads.squad("Alpha", 1, 2, 2, 1);
        LeagueTeam team = NumberedTeams.numbered(roster);

        MatchSquad matchSquad = assembler.assemble(team, Absences.none(), ROUND, MATCH_SEED);

        assertThat(matchSquad.youth()).hasSize(9);
        assertThat(matchSquad.youth()).extracting(Player::role)
                .containsExactly(Role.DEFENDER, Role.DEFENDER, Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD,
                        Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER, Role.MIDFIELDER);
    }

    @Test
    void withMoreThanFifteenAvailablePlayersThereAreNoPrimavera() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 0, 1, 1, 0));

        MatchSquad matchSquad = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(matchSquad.unavailable()).hasSize(2);
        assertThat(matchSquad.youth()).isEmpty();
        assertThat(matchSquad.squad()).isSameAs(roster);
    }

    @Test
    void exactlyFifteenAvailablePlayersNeedNoPrimavera() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 0, 1, 1, 1));

        MatchSquad matchSquad = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(matchSquad.unavailable()).hasSize(3);
        assertThat(matchSquad.youth()).isEmpty();
    }

    @Test
    void fourteenAvailablePlayersGetOnePrimavera() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 0, 1, 1, 2));

        MatchSquad matchSquad = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(matchSquad.youth()).extracting(Player::role).containsExactly(Role.MIDFIELDER);
    }

    @Test
    void twelveAvailablePlayersWithoutAGoalkeeperGetAGoalkeeperAndTheBench() {
        Squad roster = RosterSquads.squad("Alpha", 2, 6, 4, 2);
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 2, 0, 0, 0));

        MatchSquad matchSquad = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(matchSquad.unavailable()).extracting(Player::role).containsOnly(Role.GOALKEEPER);
        assertThat(matchSquad.youth()).extracting(Player::role)
                .containsExactly(Role.GOALKEEPER, Role.MIDFIELDER, Role.MIDFIELDER);
    }

    @Test
    void aGoalkeeperIsAddedWhenEveryGoalkeeperIsAbsentEvenWithEnoughPlayers() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 2, 0, 0, 0));

        MatchSquad matchSquad = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(matchSquad.youth()).extracting(Player::role).containsExactly(Role.GOALKEEPER);
    }

    @Test
    void anAbsenceThatIsOverByTheRoundDoesNotMakeThePlayerUnavailable() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, ROUND, rosterPlayers(roster, 1, 2, 3, 3));

        MatchSquad matchSquad = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(matchSquad.unavailable()).isEmpty();
        assertThat(matchSquad.youth()).isEmpty();
    }

    @Test
    void primaveraNamesAreUniqueAlsoAgainstTheRoster() {
        Squad roster = RosterSquads.withPlayers(RosterSquads.squad("Alpha", 1, 4, 3, 1),
                RosterSquads.outsider("Primavera 9.1", Role.MIDFIELDER));
        LeagueTeam team = NumberedTeams.numbered(roster);
        assertThat(roster.players()).hasSize(10);

        MatchSquad matchSquad = assembler.assemble(team, Absences.none(), ROUND, MATCH_SEED);

        assertThat(matchSquad.youth()).extracting(Player::name).containsExactly("Primavera 9.2", "Primavera 9.3",
                "Primavera 9.4", "Primavera 9.5", "Primavera 9.6");
        assertThat(matchSquad.squad().players()).extracting(Player::name).doesNotHaveDuplicates();
    }

    @Test
    void theSameMatchGivesTheSamePrimavera() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 1, 2, 3, 3));

        MatchSquad first = assembler.assemble(team, absences, ROUND, MATCH_SEED);
        MatchSquad second = assembler.assemble(team, absences, ROUND, MATCH_SEED);

        assertThat(first.youth()).isEqualTo(second.youth());
        assertThat(first).isEqualTo(second);
    }

    @Test
    void aDifferentMatchSeedGivesDifferentPrimavera() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);
        Absences absences = absentUntilRound(team, 99, rosterPlayers(roster, 1, 2, 3, 3));

        MatchSquad first = assembler.assemble(team, absences, ROUND, MATCH_SEED);
        MatchSquad second = assembler.assemble(team, absences, ROUND, MATCH_SEED + 1);

        assertThat(first.youth()).isNotEqualTo(second.youth());
    }

    @Test
    void theRoundIsPartOfThePrimaveraNames() {
        Squad roster = RosterSquads.squad("Alpha", 1, 4, 5, 0);
        LeagueTeam team = NumberedTeams.numbered(roster);

        MatchSquad matchSquad = assembler.assemble(team, Absences.none(), 21, MATCH_SEED);

        assertThat(matchSquad.youth()).extracting(Player::name).containsExactly("Primavera 21.1", "Primavera 21.2",
                "Primavera 21.3", "Primavera 21.4", "Primavera 21.5");
    }

    @Test
    void nullArgumentsAreRejected() {
        Squad roster = RosterSquads.fullRoster("Alpha");
        LeagueTeam team = NumberedTeams.numbered(roster);

        assertThatNullPointerException().isThrownBy(() -> assembler.assemble(null, Absences.none(), 1, 1L))
                .withMessageContaining("team");
        assertThatNullPointerException().isThrownBy(() -> assembler.assemble(team, null, 1, 1L))
                .withMessageContaining("absences");
        assertThatNullPointerException().isThrownBy(() -> new MatchSquadAssembler(null,
                new PrimaveraGenerator(PrimaveraProfile.defaults(), LEAGUE_SCALE), new MatchSeedDeriver(),
                CoachConfig.defaults()))
                .withMessageContaining("rules");
    }

    @Test
    void aMatchSquadWithoutAbsencesNorPrimaveraIsTheSquadItself() {
        Squad roster = RosterSquads.fullRoster("Alpha");

        MatchSquad plain = MatchSquad.of(roster);

        assertThat(plain.squad()).isSameAs(roster);
        assertThat(plain.unavailable()).isEmpty();
        assertThat(plain.youth()).isEmpty();
    }

    private List<Player> rosterPlayers(Squad roster, int goalkeepers, int defenders, int midfielders, int forwards) {
        List<Player> chosen = new ArrayList<>();
        addFirst(chosen, roster, Role.GOALKEEPER, goalkeepers);
        addFirst(chosen, roster, Role.DEFENDER, defenders);
        addFirst(chosen, roster, Role.MIDFIELDER, midfielders);
        addFirst(chosen, roster, Role.FORWARD, forwards);
        return chosen;
    }

    private void addFirst(List<Player> chosen, Squad roster, Role role, int count) {
        for (int number = 1; number <= count; number++) {
            chosen.add(RosterSquads.player(roster, role, number));
        }
    }

    private Absences absentUntilRound(LeagueTeam team, int returnRound, List<Player> absent) {
        Absence injury = new Absence(AbsenceCause.INJURED, returnRound);
        return NumberedTeams.absentUntilRound(team, injury, absent);
    }
}
