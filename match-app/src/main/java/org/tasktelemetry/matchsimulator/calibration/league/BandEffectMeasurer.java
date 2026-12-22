package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.BandEffect;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleBand;
import org.tasktelemetry.matchsimulator.league.management.morale.MoraleProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.simulation.SimulatedFixture;

public final class BandEffectMeasurer {

    private static final int WIN_POINTS = 3;
    private static final int DRAW_POINTS = 1;

    private final LeagueSimulator simulator;
    private final MoraleProfile profile;
    private final Map<MoraleBand, Integer> tenthsOfBand;

    public BandEffectMeasurer(LeagueSimulator simulator, MoraleProfile profile) {
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.profile = Objects.requireNonNull(profile, "profile must not be null");
        this.tenthsOfBand = firstTenthsOfEveryBand(profile);
    }

    public List<BandEffect> measure(League league) {
        Season season = Season.started(league);
        List<RoundFixture> fixtures = fixturesOfTheFirstGroup(league);
        Map<MoraleBand, Tally> tallies = emptyTallies();
        for (RoundFixture played : fixtures) {
            measureFixture(season, played, tallies);
        }
        return effectsOf(tallies);
    }

    private void measureFixture(Season season, RoundFixture played, Map<MoraleBand, Tally> tallies) {
        LeagueMorale neutralMorale = LeagueMorale.neutral();
        MatchResult baseline = playWithMorale(season, played, neutralMorale);
        Fixture fixture = played.fixture();
        for (MoraleBand band : MoraleBand.values()) {
            Tally tally = tallies.get(band);
            TeamScore homeGain = gainOfTeamInBand(season, played, band, fixture.home(), baseline);
            TeamScore awayGain = gainOfTeamInBand(season, played, band, fixture.away(), baseline);
            tally.add(homeGain);
            tally.add(awayGain);
        }
    }

    private TeamScore gainOfTeamInBand(Season season, RoundFixture played, MoraleBand band, String teamName,
            MatchResult baseline) {
        int tenths = tenthsOfBand.get(band);
        TeamMorale teamMorale = new TeamMorale(tenths, 0, 0);
        LeagueMorale morale = LeagueMorale.neutral().with(teamName, teamMorale);
        MatchResult withBand = playWithMorale(season, played, morale);
        TeamScore before = TeamScore.of(baseline, teamName);
        TeamScore after = TeamScore.of(withBand, teamName);
        return after.minus(before);
    }

    private MatchResult playWithMorale(Season season, RoundFixture played, LeagueMorale morale) {
        season.recordMorale(morale);
        SimulatedFixture simulated = simulator.playFixture(season, played.round(), played.fixture());
        return simulated.result();
    }

    private List<BandEffect> effectsOf(Map<MoraleBand, Tally> tallies) {
        List<BandEffect> effects = new ArrayList<>();
        for (MoraleBand band : MoraleBand.values()) {
            Tally tally = tallies.get(band);
            double factor = profile.factorOf(band);
            BandEffect effect = tally.toEffect(band, factor);
            effects.add(effect);
        }
        return effects;
    }

    private static List<RoundFixture> fixturesOfTheFirstGroup(League league) {
        LeagueGroup group = league.groups().get(0);
        SeasonCalendar calendar = group.calendar();
        List<RoundFixture> fixtures = new ArrayList<>();
        for (int round = 1; round <= calendar.roundCount(); round++) {
            for (Fixture fixture : calendar.fixturesOf(round)) {
                RoundFixture played = new RoundFixture(round, fixture);
                fixtures.add(played);
            }
        }
        return fixtures;
    }

    private static Map<MoraleBand, Tally> emptyTallies() {
        Map<MoraleBand, Tally> tallies = new EnumMap<>(MoraleBand.class);
        for (MoraleBand band : MoraleBand.values()) {
            Tally tally = new Tally();
            tallies.put(band, tally);
        }
        return tallies;
    }

    private static Map<MoraleBand, Integer> firstTenthsOfEveryBand(MoraleProfile profile) {
        Map<MoraleBand, Integer> tenths = new EnumMap<>(MoraleBand.class);
        for (int value = profile.minimumTenths(); value <= profile.maximumTenths(); value++) {
            MoraleBand band = profile.bandOf(value);
            tenths.putIfAbsent(band, value);
        }
        return tenths;
    }

    private record RoundFixture(int round, Fixture fixture) {
    }

    private record TeamScore(int points, int goalDifference) {

        private static TeamScore of(MatchResult result, String teamName) {
            boolean playedAtHome = result.home().equals(teamName);
            int scored = playedAtHome ? result.homeGoals() : result.awayGoals();
            int conceded = playedAtHome ? result.awayGoals() : result.homeGoals();
            int points = pointsOf(scored, conceded);
            int goalDifference = scored - conceded;
            return new TeamScore(points, goalDifference);
        }

        private TeamScore minus(TeamScore other) {
            int pointsDifference = points - other.points;
            int goalDifferenceDifference = goalDifference - other.goalDifference;
            return new TeamScore(pointsDifference, goalDifferenceDifference);
        }

        private static int pointsOf(int scored, int conceded) {
            if (scored > conceded) {
                return WIN_POINTS;
            }
            if (scored == conceded) {
                return DRAW_POINTS;
            }
            return 0;
        }
    }

    private static final class Tally {

        private int observations;
        private int pointsGain;
        private int goalDifferenceGain;

        private void add(TeamScore gain) {
            observations++;
            pointsGain += gain.points();
            goalDifferenceGain += gain.goalDifference();
        }

        private BandEffect toEffect(MoraleBand band, double factor) {
            return new BandEffect(band, factor, observations, pointsGain, goalDifferenceGain);
        }
    }
}
