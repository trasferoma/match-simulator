package org.tasktelemetry.matchsimulator.calibration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.league.generation.SquadGenerator;
import org.tasktelemetry.matchsimulator.league.generation.SquadSpecification;

public final class LeagueGenerator {

    private static final AgeProfile DEFAULT_AGE_PROFILE = AgeProfile.defaults();

    private final BenchConfig config;
    private final SquadGenerator squadGenerator;

    public LeagueGenerator(BenchConfig config, RoleProfiles profiles) {
        this(config, profiles, DEFAULT_AGE_PROFILE);
    }

    public LeagueGenerator(BenchConfig config, RoleProfiles profiles, AgeProfile ageProfile) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        int individualVariation = config.individualVariation();
        this.squadGenerator = new SquadGenerator(individualVariation, profiles, ageProfile);
        squadGenerator.requireStrengthInScale(config.weakestStrength());
        squadGenerator.requireStrengthInScale(config.strongestStrength());
    }

    public List<Squad> generate(long seed) {
        MatchRandom random = new MatchRandom(seed);
        List<Squad> squads = new ArrayList<>();
        for (int index = 0; index < config.teamCount(); index++) {
            int strength = strengthOf(index);
            Squad squad = generateSquad(index, strength, random);
            squads.add(squad);
        }
        return squads;
    }

    public int strengthOf(int teamIndex) {
        int span = config.strongestStrength() - config.weakestStrength();
        int steps = config.teamCount() - 1;
        int scaledNumerator = 2 * teamIndex * span + steps;
        int increment = scaledNumerator / (2 * steps);
        return config.weakestStrength() + increment;
    }

    public String nameOf(int teamIndex) {
        return String.format(Locale.ROOT, "Team %02d", teamIndex);
    }

    public String coachNameOf(int teamIndex) {
        return String.format(Locale.ROOT, "Coach %02d", teamIndex);
    }

    public Squad generateSquad(int teamIndex, int strength, MatchRandom random) {
        String name = nameOf(teamIndex);
        String coachName = coachNameOf(teamIndex);
        List<String> playerNames = playerNamesOf(name);
        SquadSpecification specification = new SquadSpecification(name, coachName, config.coachTacticalReading(),
                playerNames, strength);
        return squadGenerator.generate(specification, random);
    }

    private List<String> playerNamesOf(String teamName) {
        return IntStream.rangeClosed(1, SquadGenerator.ROSTER_SIZE)
                .mapToObj(position -> teamName + " P" + position)
                .toList();
    }
}
