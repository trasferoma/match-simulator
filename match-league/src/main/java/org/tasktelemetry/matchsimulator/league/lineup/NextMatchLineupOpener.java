package org.tasktelemetry.matchsimulator.league.lineup;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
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
        Squad roster = userRosterOf(season);
        return seedOfTheNextUserMatch(season)
                .map(matchSeed -> assembleMatchSquad(season, roster, matchSeed))
                .orElseGet(() -> MatchSquad.of(roster));
    }

    public LineupDesk open(Season season) {
        MatchSquad matchSquad = matchSquadOf(season);
        Optional<LineupDraft> remembered = season.userLineup();
        return remembered
                .map(draft -> LineupDesk.open(matchSquad, draft, config))
                .orElseGet(() -> LineupDesk.openEmpty(matchSquad, config));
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

    private MatchSquad assembleMatchSquad(Season season, Squad roster, long matchSeed) {
        int round = season.nextRound();
        Absences absences = season.absences();
        return assembler.assemble(roster, absences, round, matchSeed);
    }

    private Squad userRosterOf(Season season) {
        League league = season.league();
        String userTeamName = league.userTeam()
                .orElseThrow(() -> new IllegalArgumentException("the season league has no user team"));
        LeagueTeam userTeam = league.teamNamed(userTeamName);
        return userTeam.squad();
    }
}
