package org.tasktelemetry.matchsimulator.league.cup;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

public final class UserCupMatchFinder {

    private final CupDrawer drawer;
    private final MatchSeedDeriver seeds;

    public UserCupMatchFinder(CupDrawer drawer, MatchSeedDeriver seeds) {
        this.drawer = Objects.requireNonNull(drawer, "cup drawer must not be null");
        this.seeds = Objects.requireNonNull(seeds, "seeds must not be null");
    }

    public static UserCupMatchFinder standard() {
        MatchSeedDeriver seeds = new MatchSeedDeriver();
        CupDrawer drawer = new CupDrawer(seeds);
        return new UserCupMatchFinder(drawer, seeds);
    }

    public Optional<UserCupMatch> waitingMatchOf(Season season) {
        OptionalInt waitingTurn = season.pendingCupTurn();
        Optional<String> userTeam = season.league().userTeam();
        if (waitingTurn.isEmpty() || userTeam.isEmpty()) {
            return Optional.empty();
        }
        League league = season.league();
        List<String> survivors = season.cupSurvivors();
        CupDraw draw = drawer.draw(league.seed(), waitingTurn.getAsInt(), survivors);
        OptionalInt drawnTie = draw.tieIndexOf(userTeam.get());
        if (drawnTie.isEmpty()) {
            return Optional.empty();
        }
        int tieIndex = drawnTie.getAsInt();
        Fixture tie = draw.ties().get(tieIndex);
        long seed = seeds.cupSeedOf(league.seed(), draw.turn(), tieIndex);
        UserCupMatch match = new UserCupMatch(draw.turn(), survivors.size(), tie, seed);
        return Optional.of(match);
    }
}
