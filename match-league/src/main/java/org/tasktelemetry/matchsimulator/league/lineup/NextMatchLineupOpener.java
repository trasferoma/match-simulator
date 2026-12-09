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

    public NextMatchLineupOpener(
            MatchSquadAssembler assembler, MatchSeedDeriver seeds, UserLineupReadiness readiness,
            CoachConfig config) {
        this.assembler = Objects.requireNonNull(assembler, "match squad assembler must not be null");
        this.seeds = Objects.requireNonNull(seeds, "match seed deriver must not be null");
        this.readiness = Objects.requireNonNull(readiness, "lineup readiness must not be null");
        this.config = Objects.requireNonNull(config, "coach configuration must not be null");
    }

    public MatchSquad matchSquadOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        Squad roster = userRosterOf(season);
        return season.userFixtureOfNextRound()
                .map(fixture -> assembleMatchSquad(season, roster, fixture))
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

    private MatchSquad assembleMatchSquad(Season season, Squad roster, Fixture fixture) {
        League league = season.league();
        int round = season.nextRound();
        long matchSeed = seeds.seedOf(league.seed(), round, fixture);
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
