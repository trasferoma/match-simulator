package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.AvailabilityRules;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquadAssembler;
import org.tasktelemetry.matchsimulator.league.availability.UserLineupReadiness;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.PrimaveraGenerator;
import org.tasktelemetry.matchsimulator.league.generation.PrimaveraProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamStrengthFactorRule;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

public final class FixtureSidesAssembler {

    private final MatchSquadAssembler squadAssembler;
    private final UserLineupReadiness readiness;
    private final TeamStrengthFactorRule strengthFactorRule;

    public FixtureSidesAssembler(MatchSquadAssembler squadAssembler, UserLineupReadiness readiness) {
        this(squadAssembler, readiness, TeamStrengthFactorRule.standard());
    }

    public FixtureSidesAssembler(MatchSquadAssembler squadAssembler, UserLineupReadiness readiness,
            TeamStrengthFactorRule strengthFactorRule) {
        this.squadAssembler = Objects.requireNonNull(squadAssembler, "match squad assembler must not be null");
        this.readiness = Objects.requireNonNull(readiness, "user lineup readiness must not be null");
        this.strengthFactorRule = Objects.requireNonNull(strengthFactorRule,
                "team strength factor rule must not be null");
    }

    public static FixtureSidesAssembler standard() {
        TeamStrengthFactorRule strengthFactorRule = TeamStrengthFactorRule.standard();
        return standard(strengthFactorRule);
    }

    public static FixtureSidesAssembler standard(TeamStrengthFactorRule strengthFactorRule) {
        AvailabilityRules rules = new AvailabilityRules();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale leagueScale = scaleDeriver.derive(leagueProfile);
        PrimaveraProfile primaveraProfile = PrimaveraProfile.defaults();
        PrimaveraGenerator generator = new PrimaveraGenerator(primaveraProfile, leagueScale);
        MatchSeedDeriver seeds = new MatchSeedDeriver();
        CoachConfig coachConfig = CoachConfig.defaults();
        MatchSquadAssembler squadAssembler = new MatchSquadAssembler(rules, generator, seeds, coachConfig);
        UserLineupReadiness readiness = new UserLineupReadiness();
        return new FixtureSidesAssembler(squadAssembler, readiness, strengthFactorRule);
    }

    public FixtureSides assemble(Season season, int round, long matchSeed, Fixture fixture) {
        FixtureSide home = assembleSide(season, round, matchSeed, fixture.home());
        FixtureSide away = assembleSide(season, round, matchSeed, fixture.away());
        return new FixtureSides(home, away);
    }

    private FixtureSide assembleSide(Season season, int round, long matchSeed, String teamName) {
        LeagueTeam team = season.league().teamNamed(teamName);
        MatchSquad matchSquad = assembleMatchSquad(season, team, round, matchSeed);
        SideSelection selection = selectionOf(season, teamName, matchSquad);
        return new FixtureSide(matchSquad, selection);
    }

    private MatchSquad assembleMatchSquad(Season season, LeagueTeam team, int round, long matchSeed) {
        Absences absences = season.absences();
        return squadAssembler.assemble(team, absences, round, matchSeed);
    }

    private SideSelection selectionOf(Season season, String teamName, MatchSquad matchSquad) {
        SideSelection selection = baseSelectionOf(season, teamName, matchSquad);
        double strengthFactor = strengthFactorRule.factorOf(season, teamName);
        return selection.withStrengthFactor(strengthFactor);
    }

    private SideSelection baseSelectionOf(Season season, String teamName, MatchSquad matchSquad) {
        List<Player> unavailable = matchSquad.unavailable();
        boolean isUserTeam = teamName.equals(season.league().userTeamName());
        boolean playsTheRememberedLineup = isUserTeam && readiness.isReady(season, matchSquad);
        if (!playsTheRememberedLineup) {
            return SideSelection.of(unavailable);
        }
        LineupDraft playableLineup = playableLineupOf(season, matchSquad);
        return SideSelection.chosen(unavailable, playableLineup);
    }

    private LineupDraft playableLineupOf(Season season, MatchSquad matchSquad) {
        Optional<LineupDraft> playable = readiness.playableLineupOf(season, matchSquad);
        return playable.orElseThrow();
    }
}
