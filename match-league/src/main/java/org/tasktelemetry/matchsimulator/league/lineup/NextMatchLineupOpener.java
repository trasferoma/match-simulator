package org.tasktelemetry.matchsimulator.league.lineup;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquadAssembler;
import org.tasktelemetry.matchsimulator.league.availability.UserLineupReadiness;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatch;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatchFinder;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

public final class NextMatchLineupOpener {

    private final MatchSquadAssembler assembler;
    private final MatchSeedDeriver seeds;
    private final UserLineupReadiness readiness;
    private final CoachConfig config;
    private final UserCupMatchFinder cupMatches;

    public NextMatchLineupOpener(
            MatchSquadAssembler assembler, MatchSeedDeriver seeds, UserLineupReadiness readiness,
            CoachConfig config, UserCupMatchFinder cupMatches) {
        this.assembler = Objects.requireNonNull(assembler, "match squad assembler must not be null");
        this.seeds = Objects.requireNonNull(seeds, "match seed deriver must not be null");
        this.readiness = Objects.requireNonNull(readiness, "lineup readiness must not be null");
        this.config = Objects.requireNonNull(config, "coach configuration must not be null");
        this.cupMatches = Objects.requireNonNull(cupMatches, "cup match finder must not be null");
    }

    public MatchSquad matchSquadOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        LeagueTeam userTeam = userTeamOf(season);
        return seedOfTheNextUserMatch(season)
                .map(matchSeed -> assembleMatchSquad(season, userTeam, matchSeed))
                .orElseGet(() -> MatchSquad.of(userTeam.squad()));
    }

    public LineupDesk open(Season season) {
        MatchSquad matchSquad = matchSquadOf(season);
        Optional<LineupDraft> remembered = season.userLineup();
        return remembered
                .map(draft -> LineupDesk.open(matchSquad, draft, config))
                .orElseGet(() -> LineupDesk.openEmpty(matchSquad, config));
    }

    public LineupDesk reopen(Season season, LineupDraft parked) {
        Objects.requireNonNull(parked, "parked lineup must not be null");
        MatchSquad matchSquad = matchSquadOf(season);
        return LineupDesk.open(matchSquad, parked, config);
    }

    public Optional<LineupDraft> readyLineupOf(Season season) {
        MatchSquad matchSquad = matchSquadOf(season);
        if (season.isOver()) {
            return Optional.empty();
        }
        return readiness.readyLineupOf(season, matchSquad);
    }

    private Optional<Long> seedOfTheNextUserMatch(Season season) {
        return cupMatches.waitingMatchOf(season)
                .map(UserCupMatch::seed)
                .or(() -> seedOfTheNextLeagueMatch(season));
    }

    private Optional<Long> seedOfTheNextLeagueMatch(Season season) {
        return season.userFixtureOfNextRound()
                .map(fixture -> leagueSeedOf(season, fixture));
    }

    private long leagueSeedOf(Season season, Fixture fixture) {
        League league = season.league();
        int round = season.nextRound();
        return seeds.seedOf(league.seed(), round, fixture);
    }

    private MatchSquad assembleMatchSquad(Season season, LeagueTeam userTeam, long matchSeed) {
        int round = season.nextRound();
        Absences absences = season.absences();
        return assembler.assemble(userTeam, absences, round, matchSeed);
    }

    private LeagueTeam userTeamOf(Season season) {
        League league = season.league();
        String userTeamName = league.userTeam()
                .orElseThrow(() -> new IllegalArgumentException("the season league has no user team"));
        return league.teamNamed(userTeamName);
    }
}
