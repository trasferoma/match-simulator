package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;
import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.percent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.agents.ComparisonSampler.Pairing;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticVariant;
import org.tasktelemetry.matchsimulator.calibration.tactics.TacticalMatchPreparation;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;

final class TalentMeter {

    private static final String CRITERION = "21";
    private static final int STRENGTH = 65;
    private static final double MINIMUM_GOAL_GROWTH = 0.5;
    private static final double MAXIMUM_WIN_GAIN = 0.15;
    private static final Gifts ORDINARY = new Gifts(62, 73, 76, 61, 70);
    private static final Gifts OUTSTANDING = new Gifts(88, 96, 94, 92, 97);

    private final ComparisonSampler sampler;
    private final MatchRunner runner;
    private final TacticalMatchPreparation preparation;
    private final TacticVariant reference;

    TalentMeter(ComparisonSampler sampler, MatchRunner runner, TacticalMatchPreparation preparation,
            TacticVariant reference) {
        this.sampler = Objects.requireNonNull(sampler, "sampler must not be null");
        this.runner = Objects.requireNonNull(runner, "match runner must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        this.reference = Objects.requireNonNull(reference, "reference tactic must not be null");
    }

    private record Gifts(int passing, int dribbling, int shooting, int positioning, int pace) {

        private Player grantedTo(Player player) {
            PlayerAttributes own = player.attributes();
            PlayerAttributes attributes = new PlayerAttributes(passing, dribbling, shooting, own.tackling(),
                    positioning, pace, own.aerial(), own.goalkeeping(), own.stamina());
            return new Player(player.name(), player.role(), player.age(), attributes, player.traits());
        }
    }

    private record Tally(int matches, int forwardGoals, int wins) {

        private Tally plus(Tally other) {
            return new Tally(matches + other.matches, forwardGoals + other.forwardGoals, wins + other.wins);
        }

        private double goalsPerMatch() {
            return (double) forwardGoals / matches;
        }

        private double winShare() {
            return (double) wins / matches;
        }
    }

    List<Row> measure(int matches) {
        List<Pairing> pairings = sampler.draw(matches, STRENGTH, STRENGTH);
        List<Row> rows = new ArrayList<>();
        for (EngineChoice choice : EngineChoice.values()) {
            List<Row> engineRows = measureEngine(pairings, choice);
            rows.addAll(engineRows);
        }
        return rows;
    }

    private List<Row> measureEngine(List<Pairing> pairings, EngineChoice choice) {
        EngineConfig rules = EngineConfig.defaults();
        SimulationEngine engine = choice.create(rules);
        Tally without = tally(pairings, engine, ORDINARY);
        Tally with = tally(pairings, engine, OUTSTANDING);
        double goalsWithout = without.goalsPerMatch();
        double goalsWith = with.goalsPerMatch();
        double winShareWithout = without.winShare();
        double winShareWith = with.winShare();
        String goals = number(goalsWithout, 2) + " -> " + number(goalsWith, 2);
        String wins = percent(winShareWithout) + " -> " + percent(winShareWith);
        String label = " (" + choice.label() + "), senza -> con il fuoriclasse";
        if (choice != EngineChoice.AGENTS) {
            Row goalsInfo = Row.info(CRITERION, "gol della punta a partita" + label, goals);
            Row winsInfo = Row.info(CRITERION, "vittorie della squadra" + label, wins);
            return List.of(goalsInfo, winsInfo);
        }
        Row goalsRow = judgeGoals("gol della punta a partita" + label, goals, without, with);
        double winGain = winShareWith - winShareWithout;
        Outcome winOutcome = Outcome.of(winGain <= MAXIMUM_WIN_GAIN);
        String winThreshold = "salgono al massimo di 15 punti";
        Row winsRow = new Row(CRITERION, "vittorie della squadra" + label, winThreshold, wins, winOutcome);
        return List.of(goalsRow, winsRow);
    }

    private Row judgeGoals(String measure, String value, Tally without, Tally with) {
        String threshold = "crescono almeno del 50%";
        if (without.forwardGoals() == 0) {
            return new Row(CRITERION, measure, threshold, value, Outcome.NOT_MEASURABLE);
        }
        double growth = (with.goalsPerMatch() - without.goalsPerMatch()) / without.goalsPerMatch();
        Outcome outcome = Outcome.of(growth >= MINIMUM_GOAL_GROWTH);
        String valueWithGrowth = value + " (crescita " + percent(growth) + ")";
        return new Row(CRITERION, measure, threshold, valueWithGrowth, outcome);
    }

    private Tally tally(List<Pairing> pairings, SimulationEngine engine, Gifts gifts) {
        List<Tally> tallies = runner.measureAll(pairings, pairing -> tallyOf(pairing, engine, gifts));
        return tallies.stream()
                .reduce(Tally::plus)
                .orElseThrow();
    }

    private Tally tallyOf(Pairing pairing, SimulationEngine engine, Gifts gifts) {
        PreparedMatch prepared = pairing.preparedWith(preparation, reference, reference);
        MatchSide side = pairing.testedSide();
        Team lined = side == MatchSide.HOME ? prepared.home() : prepared.away();
        Player forward = firstForwardOf(lined);
        Player gifted = gifts.grantedTo(forward);
        Team tested = replacing(lined, forward, gifted);
        Team home = side == MatchSide.HOME ? tested : prepared.home();
        Team away = side == MatchSide.AWAY ? tested : prepared.away();
        MatchSummary summary = runner.summaryOf(engine, home, away, pairing.matchSeed());
        int goals = (int) summary.goals().stream()
                .filter(goal -> goal.side() == side)
                .filter(goal -> goal.scorer().equals(gifted))
                .count();
        boolean won = summary.officialScore().leadOf(side) > 0;
        return new Tally(1, goals, won ? 1 : 0);
    }

    private Player firstForwardOf(Team team) {
        return team.starters().stream()
                .filter(starter -> starter.role() == Role.FORWARD)
                .filter(starter -> team.sectorOfStarter(starter) == Role.FORWARD)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("the lineup of " + team.name() + " has no forward"));
    }

    private Team replacing(Team team, Player leaving, Player entering) {
        List<Player> starters = team.starters().stream()
                .map(starter -> starter.equals(leaving) ? entering : starter)
                .toList();
        return new Team(team.name(), team.style(), starters, team.bench(), team.startingSectors(),
                team.strengthFactor());
    }
}
