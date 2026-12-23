package org.tasktelemetry.matchsimulator.league.lineup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.AvailabilityRules;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquadAssembler;
import org.tasktelemetry.matchsimulator.league.availability.UserLineupReadiness;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatchFinder;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.PrimaveraGenerator;
import org.tasktelemetry.matchsimulator.league.generation.PrimaveraProfile;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

class NextMatchLineupOpenerTest {

    private static final long LEAGUE_SEED = 77L;
    private static final String USER_TEAM = "Rossi";
    private static final int ABSENT_DEFENDERS = 6;
    private static final int ABSENT_MIDFIELDERS = 3;
    private static final int ABSENT_UNTIL_THE_END = 99;

    private final MatchSeedDeriver seeds = new MatchSeedDeriver();
    private final MatchSquadAssembler assembler = standardAssembler(seeds);
    private final NextMatchLineupOpener opener = new NextMatchLineupOpener(assembler, seeds,
            new UserLineupReadiness(), CoachConfig.defaults(), UserCupMatchFinder.standard());

    @Test
    void withAWaitingCupTurnTheSquadIsAssembledWithTheSeedOfTheCupTieOfTheUser() {
        League league = league(USER_TEAM);
        LeagueTeam team = league.teamNamed(USER_TEAM);
        Absences absences = nineAbsentStarters(team);
        Season season = CupSeasons.firstTurnWaiting(league, absences);
        int round = season.nextRound();
        MatchSquad withTheCupSeed = assembler.assemble(team, absences, round, cupSeedOfTheUser(season));
        MatchSquad withTheLeagueSeed = assembler.assemble(team, absences, round, leagueSeedOfTheUser(season));

        MatchSquad matchSquad = opener.matchSquadOf(season);

        assertThat(matchSquad.youth()).isNotEmpty();
        assertThat(matchSquad).isEqualTo(withTheCupSeed);
        assertThat(matchSquad.youth()).isNotEqualTo(withTheLeagueSeed.youth());
    }

    @Test
    void withoutAWaitingTurnTheSquadIsAssembledWithTheSeedOfTheLeagueFixture() {
        League league = league(USER_TEAM);
        LeagueTeam team = league.teamNamed(USER_TEAM);
        Absences absences = nineAbsentStarters(team);
        Season season = new Season(league, List.of(), absences);
        MatchSquad expected = assembler.assemble(team, absences, 1, leagueSeedOfTheUser(season));

        MatchSquad matchSquad = opener.matchSquadOf(season);

        assertThat(matchSquad).isEqualTo(expected);
    }

    @Test
    void theDeskOfTheCupMatchOpensOnTheSquadOfTheCupMatch() {
        League league = league(USER_TEAM);
        LeagueTeam team = league.teamNamed(USER_TEAM);
        Absences absences = nineAbsentStarters(team);
        Season season = CupSeasons.firstTurnWaiting(league, absences);

        LineupDesk desk = opener.open(season);

        assertThat(desk.matchSquad()).isEqualTo(opener.matchSquadOf(season));
    }

    @Test
    void reopeningAParkedDraftShowsTheCurrentRosterAndKeepsTheLettersOfTheStayingPlayers() {
        League league = league(USER_TEAM);
        LeagueTeam team = league.teamNamed(USER_TEAM);
        Squad roster = team.squad();
        Player staying = RosterSquads.player(roster, Role.GOALKEEPER, 1);
        Player sold = RosterSquads.player(roster, Role.DEFENDER, 1);
        Season before = new Season(league, List.of(), Absences.none());
        LineupDraft parked = opener.open(before).draft()
                .withLetter(staying, LineupLetter.GOALKEEPER)
                .withLetter(sold, LineupLetter.DEFENDER);
        Player bought = RosterSquads.outsider("Nuovo portiere", Role.GOALKEEPER);
        List<Player> players = Stream.concat(roster.players().stream().filter(player -> !player.equals(sold)),
                Stream.of(bought)).toList();
        Squad changedRoster = new Squad(roster.name(), roster.coach(), players);
        List<PlayerId> ids = Stream.concat(
                roster.players().stream().filter(player -> !player.equals(sold)).map(player -> team.idOf(player.name())),
                Stream.of(new PlayerId(league.nextPlayerId()))).toList();
        League changedLeague = league.withNextPlayerId(league.nextPlayerId() + 1)
                .withTeam(new LeagueTeam(changedRoster, team.tier(), ids));
        Season after = new Season(changedLeague, List.of(), Absences.none());

        LineupDesk desk = opener.reopen(after, parked);

        assertThat(desk.matchSquad().squad().players()).contains(bought).doesNotContain(sold);
        assertThat(desk.draft().letterOf(staying)).contains(LineupLetter.GOALKEEPER);
        assertThat(desk.draft().letterOf(sold)).isEmpty();
    }

    @Test
    void withoutARememberedLineupThereIsNoReadyLineupInTheCupEither() {
        Season season = CupSeasons.firstTurnWaiting(league(USER_TEAM), Absences.none());

        assertThat(opener.readyLineupOf(season)).isEmpty();
    }

    @Test
    void aNullSeasonIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> opener.matchSquadOf(null));
    }

    private long cupSeedOfTheUser(Season season) {
        CupDraw draw = CupDrawer.standard().draw(LEAGUE_SEED, 1, season.cupSurvivors());
        int tieIndex = draw.tieIndexOf(USER_TEAM).orElseThrow();
        return seeds.cupSeedOf(LEAGUE_SEED, 1, tieIndex);
    }

    private long leagueSeedOfTheUser(Season season) {
        Fixture fixture = season.userFixtureOfNextRound().orElseThrow();
        return seeds.seedOf(LEAGUE_SEED, season.nextRound(), fixture);
    }

    private static Absences nineAbsentStarters(LeagueTeam team) {
        Squad roster = team.squad();
        Absence absence = new Absence(AbsenceCause.INJURED, ABSENT_UNTIL_THE_END);
        Stream<Player> defenders = IntStream.rangeClosed(1, ABSENT_DEFENDERS)
                .mapToObj(number -> RosterSquads.player(roster, Role.DEFENDER, number));
        Stream<Player> midfielders = IntStream.rangeClosed(1, ABSENT_MIDFIELDERS)
                .mapToObj(number -> RosterSquads.player(roster, Role.MIDFIELDER, number));
        List<Player> absent = Stream.concat(defenders, midfielders).toList();
        Absences absences = Absences.none();
        for (Player player : absent) {
            absences = absences.with(team.idOf(player.name()), absence);
        }
        return absences;
    }

    private static MatchSquadAssembler standardAssembler(MatchSeedDeriver seeds) {
        AvailabilityRules rules = new AvailabilityRules();
        PrimaveraProfile primaveraProfile = PrimaveraProfile.defaults();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale leagueScale = StarScaleDeriver.standard().derive(leagueProfile);
        PrimaveraGenerator generator = new PrimaveraGenerator(primaveraProfile, leagueScale);
        CoachConfig config = CoachConfig.defaults();
        return new MatchSquadAssembler(rules, generator, seeds, config);
    }

    private static League league(String userTeamName) {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, USER_TEAM, "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), userTeamName);
    }
}
