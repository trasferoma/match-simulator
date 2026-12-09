package org.tasktelemetry.matchsimulator.league.cup;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

public final class CupDrawer {

    private static final int MINIMUM_SURVIVORS = 2;
    private static final int TEAMS_PER_TIE = 2;

    private final MatchSeedDeriver seeds;

    public CupDrawer(MatchSeedDeriver seeds) {
        this.seeds = Objects.requireNonNull(seeds, "seeds must not be null");
    }

    public static CupDrawer standard() {
        MatchSeedDeriver seeds = new MatchSeedDeriver();
        return new CupDrawer(seeds);
    }

    public CupDraw draw(long leagueSeed, int turn, List<String> survivors) {
        requireEnoughSurvivors(survivors);
        List<String> drawnOrder = shuffle(survivors, leagueSeed, turn);
        int survivorCount = survivors.size();
        int tieCount = tieCountOf(survivorCount);
        List<Fixture> ties = pairUp(drawnOrder, tieCount);
        List<String> byes = teamsAfterTheTies(drawnOrder, tieCount);
        return new CupDraw(turn, ties, byes);
    }

    private void requireEnoughSurvivors(List<String> survivors) {
        Objects.requireNonNull(survivors, "survivors must not be null");
        if (survivors.size() < MINIMUM_SURVIVORS) {
            throw new IllegalArgumentException(
                    "a cup draw needs at least " + MINIMUM_SURVIVORS + " survivors, found " + survivors.size());
        }
    }

    private int tieCountOf(int survivorCount) {
        int largestPowerOfTwo = Integer.highestOneBit(survivorCount);
        boolean everyoneIsDrawnToPlay = survivorCount == largestPowerOfTwo;
        if (everyoneIsDrawnToPlay) {
            return survivorCount / TEAMS_PER_TIE;
        }
        return survivorCount - largestPowerOfTwo;
    }

    private List<String> shuffle(List<String> survivors, long leagueSeed, int turn) {
        long drawSeed = seeds.cupDrawSeedOf(leagueSeed, turn);
        MatchRandom random = new MatchRandom(drawSeed);
        List<String> shuffled = new ArrayList<>(survivors);
        for (int last = shuffled.size() - 1; last >= 1; last--) {
            int chosen = random.nextIntInclusive(0, last);
            swap(shuffled, chosen, last);
        }
        return shuffled;
    }

    private void swap(List<String> teams, int first, int second) {
        String firstTeam = teams.get(first);
        String secondTeam = teams.get(second);
        teams.set(first, secondTeam);
        teams.set(second, firstTeam);
    }

    private List<Fixture> pairUp(List<String> drawnOrder, int tieCount) {
        return IntStream.range(0, tieCount)
                .mapToObj(tieIndex -> tieAt(drawnOrder, tieIndex))
                .toList();
    }

    private Fixture tieAt(List<String> drawnOrder, int tieIndex) {
        int homeIndex = tieIndex * TEAMS_PER_TIE;
        String home = drawnOrder.get(homeIndex);
        String away = drawnOrder.get(homeIndex + 1);
        return new Fixture(home, away);
    }

    private List<String> teamsAfterTheTies(List<String> drawnOrder, int tieCount) {
        int firstPassingIndex = tieCount * TEAMS_PER_TIE;
        int teamCount = drawnOrder.size();
        return drawnOrder.subList(firstPassingIndex, teamCount);
    }
}
