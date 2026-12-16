package org.tasktelemetry.matchsimulator.league.roster;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementRequest;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class RosterMinimumFiller {

    private final RosterLimitRule rule;
    private final ReplacementPlayerGenerator generator;

    private RosterMinimumFiller(RosterLimitRule rule, ReplacementPlayerGenerator generator) {
        this.rule = rule;
        this.generator = generator;
    }

    public static RosterMinimumFiller of(RosterLimitsProfile profile, ReplacementPlayerGenerator generator) {
        Objects.requireNonNull(profile, "roster limits profile must not be null");
        Objects.requireNonNull(generator, "replacement player generator must not be null");
        RosterLimitRule rule = RosterLimitRule.of(profile);
        return new RosterMinimumFiller(rule, generator);
    }

    public List<Player> fill(Squad squad, Collection<String> takenNames, long seed) {
        Objects.requireNonNull(squad, "squad must not be null");
        Objects.requireNonNull(takenNames, "taken names must not be null");
        List<Player> added = new ArrayList<>();
        Squad current = squad;
        Optional<Role> roleToRestore = rule.roleToRestore(current);
        while (roleToRestore.isPresent()) {
            long youngsterSeed = SeedMixer.mix(seed, added.size());
            Role role = roleToRestore.get();
            Player youngster = createYoungster(role, current, takenNames, youngsterSeed);
            added.add(youngster);
            current = withPlayer(current, youngster);
            roleToRestore = rule.roleToRestore(current);
        }
        return List.copyOf(added);
    }

    private Player createYoungster(Role role, Squad current, Collection<String> takenNames, long youngsterSeed) {
        ReplacementRequest request = new ReplacementRequest(current.name(), youngsterSeed);
        return generator.replaceRole(role, current.players(), takenNames, request);
    }

    private Squad withPlayer(Squad squad, Player player) {
        List<Player> players = new ArrayList<>(squad.players());
        players.add(player);
        return new Squad(squad.name(), squad.coach(), players);
    }
}
