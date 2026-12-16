package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementRequest;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class RosterEvolver {

    private static final String RETIREMENT_STREAM = "retirement";
    private static final String EVOLUTION_STREAM = "evolution";
    private static final String REPLACEMENT_STREAM = "roster replacement";
    private static final List<Integer> NO_POSITIONS = List.of();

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

    public RosterEvolution evolve(LeagueTeam team, RatingLedger ledger, long seasonSeed) {
        Set<String> noReleasedNames = new LinkedHashSet<>();
        return evolve(team, ledger, seasonSeed, noReleasedNames);
    }

    public RosterEvolution evolve(LeagueTeam team, RatingLedger ledger, long seasonSeed,
            Set<String> releasedNames) {
        Objects.requireNonNull(team, "team must not be null");
        Objects.requireNonNull(ledger, "rating ledger must not be null");
        Objects.requireNonNull(releasedNames, "released names must not be null");
        Set<String> retiredNames = decidedRetirementsOf(team.squad(), seasonSeed);
        return evolveLeaving(team, ledger, seasonSeed, retiredNames, releasedNames);
    }

    public Set<String> retirementsOf(Squad squad, RatingLedger ledger, long seasonSeed) {
        Objects.requireNonNull(squad, "squad must not be null");
        Objects.requireNonNull(ledger, "rating ledger must not be null");
        return decidedRetirementsOf(squad, seasonSeed);
    }

    public RosterEvolution evolve(LeagueTeam team, RatingLedger ledger, long seasonSeed, Set<String> retiredNames,
            Set<String> releasedNames) {
        Objects.requireNonNull(team, "team must not be null");
        Objects.requireNonNull(ledger, "rating ledger must not be null");
        Objects.requireNonNull(retiredNames, "retired names must not be null");
        Objects.requireNonNull(releasedNames, "released names must not be null");
        return evolveLeaving(team, ledger, seasonSeed, retiredNames, releasedNames);
    }

    public RosterEvolution evolveWithoutReplacement(LeagueTeam team, RatingLedger ledger, long seasonSeed,
            Set<String> retiredNames, Set<String> releasedNames) {
        Objects.requireNonNull(team, "team must not be null");
        Objects.requireNonNull(ledger, "rating ledger must not be null");
        Objects.requireNonNull(retiredNames, "retired names must not be null");
        Objects.requireNonNull(releasedNames, "released names must not be null");
        Squad squad = team.squad();
        Leaving leaving = leavingOf(squad, retiredNames, releasedNames);
        List<PlayerEvolution> evolved = evolveSurvivors(team, leaving.positions(), ledger, seasonSeed);
        List<Player> survivors = playersAfterEvolution(evolved);
        List<Player> retired = playersAt(squad, leaving.retiredPositions());
        List<Player> released = playersAt(squad, leaving.releasedPositions());
        List<Integer> replacedPositions = goalkeeperPositionToReplace(squad, survivors, leaving.positions());
        List<Player> arrived = replaceLeaving(squad, replacedPositions, survivors, seasonSeed);
        Squad survivorsSquad = composeSquadKeeping(squad, leaving.positions(), replacedPositions, survivors,
                arrived);
        return new RosterEvolution(squad.name(), survivorsSquad, evolved, retired, released, arrived);
    }

    private static List<Integer> goalkeeperPositionToReplace(Squad squad, List<Player> survivors,
            List<Integer> leavingPositions) {
        boolean keepsAGoalkeeper = survivors.stream()
                .anyMatch(player -> player.role() == Role.GOALKEEPER);
        if (keepsAGoalkeeper) {
            return NO_POSITIONS;
        }
        List<Player> players = squad.players();
        return leavingPositions.stream()
                .filter(position -> players.get(position).role() == Role.GOALKEEPER)
                .findFirst()
                .map(List::of)
                .orElse(NO_POSITIONS);
    }

    private static Squad composeSquadKeeping(Squad squad, List<Integer> leavingPositions,
            List<Integer> replacedPositions, List<Player> survivors, List<Player> arrived) {
        Iterator<Player> survivorsInOrder = survivors.iterator();
        Iterator<Player> arrivedInOrder = arrived.iterator();
        List<Player> roster = new ArrayList<>();
        for (int position = 0; position < squad.players().size(); position++) {
            if (replacedPositions.contains(position)) {
                roster.add(arrivedInOrder.next());
            } else if (!leavingPositions.contains(position)) {
                roster.add(survivorsInOrder.next());
            }
        }
        return new Squad(squad.name(), squad.coach(), roster);
    }

    private Set<String> decidedRetirementsOf(Squad squad, long seasonSeed) {
        List<Integer> retiredPositions = decideRetirements(squad, seasonSeed);
        return namesAt(squad, retiredPositions);
    }

    private RosterEvolution evolveLeaving(LeagueTeam team, RatingLedger ledger, long seasonSeed,
            Set<String> retiredNames, Set<String> releasedNames) {
        Squad squad = team.squad();
        Leaving leaving = leavingOf(squad, retiredNames, releasedNames);
        List<PlayerEvolution> evolved = evolveSurvivors(team, leaving.positions(), ledger, seasonSeed);
        List<Player> survivors = playersAfterEvolution(evolved);
        List<Player> retired = playersAt(squad, leaving.retiredPositions());
        List<Player> released = playersAt(squad, leaving.releasedPositions());
        List<Player> arrived = replaceLeaving(squad, leaving.positions(), survivors, seasonSeed);
        Squad evolvedSquad = composeSquad(squad, leaving.positions(), survivors, arrived);
        return new RosterEvolution(squad.name(), evolvedSquad, evolved, retired, released, arrived);
    }

    private static Leaving leavingOf(Squad squad, Set<String> retiredNames, Set<String> releasedNames) {
        requireNamesOfThePlayers("retired", squad, retiredNames);
        requireNamesOfThePlayers("released", squad, releasedNames);
        List<Integer> retiredPositions = positionsOf(squad, retiredNames);
        List<Integer> releasedPositions = releasedPositionsOf(squad, releasedNames, retiredPositions);
        List<Integer> leavingPositions = inRosterOrder(retiredPositions, releasedPositions);
        return new Leaving(retiredPositions, releasedPositions, leavingPositions);
    }

    private static void requireNamesOfThePlayers(String kind, Squad squad, Set<String> names) {
        List<String> playerNames = squad.players().stream()
                .map(Player::name)
                .toList();
        for (String name : names) {
            if (!playerNames.contains(name)) {
                throw new IllegalArgumentException(kind + " name is not a player of " + squad.name() + ": " + name);
            }
        }
    }

    private static List<Integer> positionsOf(Squad squad, Set<String> names) {
        List<Integer> positions = new ArrayList<>();
        List<Player> players = squad.players();
        for (int position = 0; position < players.size(); position++) {
            if (names.contains(players.get(position).name())) {
                positions.add(position);
            }
        }
        return positions;
    }

    private static List<Integer> releasedPositionsOf(
            Squad squad, Set<String> releasedNames, List<Integer> retiredPositions) {
        List<Integer> namedPositions = positionsOf(squad, releasedNames);
        return namedPositions.stream()
                .filter(position -> !retiredPositions.contains(position))
                .toList();
    }

    private static List<Integer> inRosterOrder(List<Integer> retiredPositions, List<Integer> releasedPositions) {
        List<Integer> leavingPositions = new ArrayList<>(retiredPositions);
        leavingPositions.addAll(releasedPositions);
        Collections.sort(leavingPositions);
        return leavingPositions;
    }

    private static Set<String> namesAt(Squad squad, List<Integer> positions) {
        Set<String> names = new LinkedHashSet<>();
        for (Player player : playersAt(squad, positions)) {
            names.add(player.name());
        }
        return names;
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
            LeagueTeam team, List<Integer> leavingPositions, RatingLedger ledger, long seasonSeed) {
        List<PlayerEvolution> evolved = new ArrayList<>();
        List<Player> players = team.squad().players();
        for (int position = 0; position < players.size(); position++) {
            if (leavingPositions.contains(position)) {
                continue;
            }
            Player player = players.get(position);
            PlayerEvolution evolution = evolvePlayer(team, player, ledger, seasonSeed);
            evolved.add(evolution);
        }
        return evolved;
    }

    private PlayerEvolution evolvePlayer(LeagueTeam team, Player player, RatingLedger ledger, long seasonSeed) {
        MatchRandom random = randomOf(EVOLUTION_STREAM, seasonSeed, team.name(), player.name());
        PlayerId id = team.idOf(player.name());
        Optional<SeasonPerformance> performance = ledger.performanceOf(id);
        int minimumMinutes = profile.results().minimumSeasonMinutes();
        OptionalInt teamMeanTenths = ledger.teamMeanTenths(team.playerIds(), minimumMinutes);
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

    private List<Player> replaceLeaving(
            Squad squad, List<Integer> leavingPositions, List<Player> survivors, long seasonSeed) {
        List<Player> arrived = new ArrayList<>();
        List<String> arrivedNames = new ArrayList<>();
        for (int position : leavingPositions) {
            Player leavingPlayer = squad.players().get(position);
            ReplacementRequest request = replacementRequestFor(squad.name(), position, seasonSeed);
            Player newcomer = replacementGenerator.replace(leavingPlayer, survivors, arrivedNames, request);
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
            Squad squad, List<Integer> leavingPositions, List<Player> survivors, List<Player> arrived) {
        Iterator<Player> survivorsInOrder = survivors.iterator();
        Iterator<Player> arrivedInOrder = arrived.iterator();
        List<Player> roster = new ArrayList<>();
        for (int position = 0; position < squad.players().size(); position++) {
            boolean isLeaving = leavingPositions.contains(position);
            Player player = isLeaving ? arrivedInOrder.next() : survivorsInOrder.next();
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

    private record Leaving(List<Integer> retiredPositions, List<Integer> releasedPositions,
            List<Integer> positions) {
    }
}
