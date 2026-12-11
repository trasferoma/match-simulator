package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record LeadersBoardView(List<LeadersGroupView> groups, int userGroupIndex) {

    public LeadersBoardView {
        Objects.requireNonNull(groups, "leaders board groups must not be null");
        groups = List.copyOf(groups);
        requireUserGroupAmongGroups(groups, userGroupIndex);
    }

    private static void requireUserGroupAmongGroups(List<LeadersGroupView> groups, int userGroupIndex) {
        boolean isAmongGroups = userGroupIndex >= 0 && userGroupIndex < groups.size();
        if (!isAmongGroups) {
            String message = "user group index must be within the " + groups.size() + " groups, was "
                    + userGroupIndex;
            throw new IllegalArgumentException(message);
        }
    }
}
