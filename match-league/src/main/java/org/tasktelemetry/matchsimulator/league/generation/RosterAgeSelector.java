package org.tasktelemetry.matchsimulator.league.generation;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;

public final class RosterAgeSelector {

    private final AgeProfile ageProfile;

    public RosterAgeSelector(AgeProfile ageProfile) {
        this.ageProfile = ageProfile;
    }

    public List<Integer> select(int rosterSize, MatchRandom random) {
        List<Integer> ages = new ArrayList<>();
        for (int position = 0; position < rosterSize; position++) {
            int age = random.nextIntInclusive(ageProfile.minimumAge(), ageProfile.maximumAge());
            ages.add(age);
        }
        return ages;
    }
}
