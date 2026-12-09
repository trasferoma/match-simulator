package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementRequest;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class RosterEvolver {

    private static final String RETIREMENT_STREAM = "retirement";
    private static final String EVOLUTION_STREAM = "evolution";
    private static final String REPLACEMENT_STREAM = "roster replacement";

    private final PlayerEvolver playerEvolver;
    private final RetirementRule retirementRule;
    private final ReplacementPlayerGenerator replacementGenerator;
    private final EvolutionProfile profile;

    public RosterEvolver(
            PlayerEvolver playerEvolver,
            RetirementRule retirementRule,
            ReplacementPlayerGenerator replacementGenerator,
            EvolutionProfile profile) {
        this.playerEvolver = Objects.requireNonNull(playerEvolver, "player evolver must not be null");
        this.retirementRule = Objects.requireNonNull(retirementRule, "retirement rule must not be null");
        this.replacementGenerator = Objects.requireNonNull(replacementGenerator,
                "replacement generator must not be null");
        this.profile = Objects.requireNonNull(profile, "evolution profile must not be null");
    }

    public RosterEvolution evolve(Squad squad, RatingLedger ledger, long seasonSeed) {
        Objects.requireNonNull(squad, "squad must not be null");
        Objects.requireNonNull(ledger, "rating ledger must not be null");
        List<Integer> retiredPositions = decideRetirements(squad, seasonSeed);
        List<PlayerEvolution> evolved = evolveSurvivors(squad, retiredPositions, ledger, seasonSeed);
        List<Player> survivors = playersAfterEvolution(evolved);
        List<Player> retired = playersAt(squad, retiredPositions);
        List<Player> arrived = replaceRetired(squad, retiredPositions, survivors, seasonSeed);
        Squad evolvedSquad = composeSquad(squad, retiredPositions, survivors, arrived);
        return new RosterEvolution(squad.name(), evolvedSquad, evolved, retired, arrived);
    }

    private List<Integer> decideRetirements(Squad squad, long seasonSeed) {
        List<Integer> retiredPositions = new ArrayList<>();
        List<Player> players = squad.players();
        for (int position = 0; position < players.size(); position++) {
            Player player = players.get(position);
            MatchRandom random = randomOf(RETIREMENT_STREAM, seasonSeed, squad.name(), player.name());
            if (retirementRule.retires(player, random)) {
                retiredPositions.add(position);
            }
        }
        return retiredPositions;
    }

    private List<PlayerEvolution> evolveSurvivors(
            Squad squad, List<Integer> retiredPositions, RatingLedger ledger, long seasonSeed) {
        List<PlayerEvolution> evolved = new ArrayList<>();
        List<Player> players = squad.players();
        for (int position = 0; position < players.size(); position++) {
            if (retiredPositions.contains(position)) {
                continue;
            }
            Player player = players.get(position);
            PlayerEvolution evolution = evolvePlayer(squad.name(), player, ledger, seasonSeed);
            evolved.add(evolution);
        }
        return evolved;
    }

    private PlayerEvolution evolvePlayer(String teamName, Player player, RatingLedger ledger, long seasonSeed) {
        MatchRandom random = randomOf(EVOLUTION_STREAM, seasonSeed, teamName, player.name());
        PlayerKey key = new PlayerKey(teamName, player.name());
        Optional<SeasonPerformance> performance = ledger.performanceOf(key);
        int minimumMinutes = profile.results().minimumSeasonMinutes();
        OptionalInt teamMeanTenths = ledger.teamMeanTenths(teamName, minimumMinutes);
        if (performance.isEmpty() || teamMeanTenths.isEmpty()) {
            return playerEvolver.evolveWithoutResults(player, random);
        }
        SeasonPerformance seasonPerformance = performance.get();
        int teamMean = teamMeanTenths.getAsInt();
        return playerEvolver.evolve(player, seasonPerformance, teamMean, random);
    }

    private static List<Player> playersAfterEvolution(List<PlayerEvolution> evolved) {
        return evolved.stream()
                .map(PlayerEvolution::after)
                .toList();
    }

    private static List<Player> playersAt(Squad squad, List<Integer> positions) {
        List<Player> players = squad.players();
        return positions.stream()
                .map(players::get)
                .toList();
    }

    private List<Player> replaceRetired(
            Squad squad, List<Integer> retiredPositions, List<Player> survivors, long seasonSeed) {
        List<Player> arrived = new ArrayList<>();
        List<String> arrivedNames = new ArrayList<>();
        for (int position : retiredPositions) {
            Player retiredPlayer = squad.players().get(position);
            ReplacementRequest request = replacementRequestFor(squad.name(), position, seasonSeed);
            Player newcomer = replacementGenerator.replace(retiredPlayer, survivors, arrivedNames, request);
            arrived.add(newcomer);
            arrivedNames.add(newcomer.name());
        }
        return arrived;
    }

    private static ReplacementRequest replacementRequestFor(String teamName, int position, long seasonSeed) {
        long streamSeed = mixedWith(seasonSeed, REPLACEMENT_STREAM);
        long teamSeed = mixedWith(streamSeed, teamName);
        long positionSeed = SeedMixer.mix(teamSeed, position);
        return new ReplacementRequest(teamName, positionSeed);
    }

    private static Squad composeSquad(
            Squad squad, List<Integer> retiredPositions, List<Player> survivors, List<Player> arrived) {
        Iterator<Player> survivorsInOrder = survivors.iterator();
        Iterator<Player> arrivedInOrder = arrived.iterator();
        List<Player> roster = new ArrayList<>();
        for (int position = 0; position < squad.players().size(); position++) {
            boolean isRetired = retiredPositions.contains(position);
            Player player = isRetired ? arrivedInOrder.next() : survivorsInOrder.next();
            roster.add(player);
        }
        return new Squad(squad.name(), squad.coach(), roster);
    }

    private static MatchRandom randomOf(String stream, long seasonSeed, String teamName, String playerName) {
        long streamSeed = mixedWith(seasonSeed, stream);
        long teamSeed = mixedWith(streamSeed, teamName);
        long playerSeed = mixedWith(teamSeed, playerName);
        return new MatchRandom(playerSeed);
    }

    private static long mixedWith(long seed, String text) {
        long textId = SeedMixer.ofText(text);
        return SeedMixer.mix(seed, textId);
    }
}
