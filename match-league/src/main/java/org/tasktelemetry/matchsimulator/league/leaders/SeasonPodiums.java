package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record SeasonPodiums(List<GroupPodium> groups) {

    public SeasonPodiums {
        Objects.requireNonNull(groups, "season podium groups must not be null");
        groups = List.copyOf(groups);
        requireUniqueGroups(groups);
    }

    public static SeasonPodiums none() {
        List<GroupPodium> noGroups = List.of();
        return new SeasonPodiums(noGroups);
    }

    public Optional<GroupPodium> podiumOf(String division, int index) {
        Objects.requireNonNull(division, "podium division must not be null");
        return groups.stream()
                .filter(group -> group.division().equals(division) && group.index() == index)
                .findFirst();
    }

    private static void requireUniqueGroups(List<GroupPodium> groups) {
        List<String> seen = new ArrayList<>();
        for (GroupPodium group : groups) {
            String groupId = group.division() + "#" + group.index();
            if (seen.contains(groupId)) {
                throw new IllegalArgumentException("season podiums must not repeat a group, repeated "
                        + group.division() + " group " + group.index());
            }
            seen.add(groupId);
        }
    }
}
