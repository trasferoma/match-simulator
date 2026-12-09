package org.tasktelemetry.matchsimulator.league.generation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class PrimaveraGenerator {

    private final PrimaveraProfile profile;
    private final StarScale scale;

    public PrimaveraGenerator(PrimaveraProfile profile, StarScale scale) {
        this.profile = Objects.requireNonNull(profile, "primavera profile must not be null");
        this.scale = Objects.requireNonNull(scale, "star scale must not be null");
    }

    public List<Player> generate(List<Role> roles, int round, Collection<String> takenNames, long seed) {
        Objects.requireNonNull(roles, "roles must not be null");
        Objects.requireNonNull(takenNames, "taken names must not be null");
        MatchRandom random = new MatchRandom(seed);
        List<String> names = chooseFreeNames(roles.size(), round, takenNames);
        List<Player> youth = new ArrayList<>();
        for (int position = 0; position < roles.size(); position++) {
            String name = names.get(position);
            Role role = roles.get(position);
            Player player = generatePlayer(name, role, random);
            youth.add(player);
        }
        return youth;
    }

    private List<String> chooseFreeNames(int count, int round, Collection<String> takenNames) {
        Set<String> taken = new LinkedHashSet<>(takenNames);
        List<String> names = new ArrayList<>();
        int number = 1;
        while (names.size() < count) {
            String candidate = profile.nameOf(round, number);
            if (!taken.contains(candidate)) {
                names.add(candidate);
            }
            number++;
        }
        return names;
    }

    private Player generatePlayer(String name, Role role, MatchRandom random) {
        int age = random.nextIntInclusive(profile.minimumAge(), profile.maximumAge());
        PlayerAttributes attributes = generateAttributes(random);
        return new Player(name, role, age, attributes);
    }

    private PlayerAttributes generateAttributes(MatchRandom random) {
        int passing = drawAttribute(random);
        int dribbling = drawAttribute(random);
        int shooting = drawAttribute(random);
        int tackling = drawAttribute(random);
        int positioning = drawAttribute(random);
        int pace = drawAttribute(random);
        int aerial = drawAttribute(random);
        int goalkeeping = drawAttribute(random);
        int stamina = drawAttribute(random);
        return new PlayerAttributes(passing, dribbling, shooting, tackling, positioning, pace, aerial, goalkeeping,
                stamina);
    }

    private int drawAttribute(MatchRandom random) {
        int drop = random.nextIntInclusive(0, profile.attributeSpread());
        int value = scale.floor() - drop;
        return Math.max(value, PlayerAttributes.MIN_VALUE);
    }
}
