package org.tasktelemetry.matchsimulator.engine.knockout;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public record ShootoutSequence(int kicksPerSide, List<Player> homeTakers, List<Player> awayTakers,
        List<Boolean> homeKicks, List<Boolean> awayKicks) {

    public ShootoutSequence {
        Objects.requireNonNull(homeTakers, "home takers must not be null");
        Objects.requireNonNull(awayTakers, "away takers must not be null");
        Objects.requireNonNull(homeKicks, "home kicks must not be null");
        Objects.requireNonNull(awayKicks, "away kicks must not be null");
        if (kicksPerSide < 1) {
            throw new IllegalArgumentException("kicks per side must be at least 1, was " + kicksPerSide);
        }
        if (homeTakers.isEmpty() || awayTakers.isEmpty()) {
            throw new IllegalArgumentException("each side needs at least one taker");
        }
        homeTakers = List.copyOf(homeTakers);
        awayTakers = List.copyOf(awayTakers);
        homeKicks = List.copyOf(homeKicks);
        awayKicks = List.copyOf(awayKicks);
        requireKicksInTurn(homeKicks, awayKicks);
    }

    public static ShootoutSequence starting(int kicksPerSide, List<Player> homePlayers, List<Player> awayPlayers) {
        Objects.requireNonNull(homePlayers, "home players must not be null");
        Objects.requireNonNull(awayPlayers, "away players must not be null");
        List<Player> homeTakers = bestShootersFirst(homePlayers);
        List<Player> awayTakers = bestShootersFirst(awayPlayers);
        List<Boolean> noKicks = List.of();
        return new ShootoutSequence(kicksPerSide, homeTakers, awayTakers, noKicks, noKicks);
    }

    public MatchSide nextSide() {
        requireNotDecided();
        if (homeKicks.size() == awayKicks.size()) {
            return MatchSide.HOME;
        }
        return MatchSide.AWAY;
    }

    public Player nextTaker() {
        MatchSide side = nextSide();
        List<Player> takers = takersOf(side);
        int takenBySide = kicksTakenBy(side);
        int takerIndex = takenBySide % takers.size();
        return takers.get(takerIndex);
    }

    public int nextKickNumber() {
        MatchSide side = nextSide();
        return kicksTakenBy(side) + 1;
    }

    public ShootoutSequence withKick(boolean scored) {
        MatchSide side = nextSide();
        List<Boolean> homeAfter = homeKicks;
        List<Boolean> awayAfter = awayKicks;
        if (side == MatchSide.HOME) {
            homeAfter = withResult(homeKicks, scored);
        } else {
            awayAfter = withResult(awayKicks, scored);
        }
        return new ShootoutSequence(kicksPerSide, homeTakers, awayTakers, homeAfter, awayAfter);
    }

    public int scoreOf(MatchSide side) {
        List<Boolean> kicks = kicksOf(side);
        return (int) kicks.stream()
                .filter(Boolean::booleanValue)
                .count();
    }

    public int kicksTakenBy(MatchSide side) {
        return kicksOf(side).size();
    }

    public boolean isDecided() {
        return isDecidedAfterEqualKicks() || isDecidedBeforeTheRegularKicksEnd();
    }

    public MatchSide winner() {
        if (!isDecided()) {
            throw new IllegalStateException("the shootout is not decided yet");
        }
        int homeScore = scoreOf(MatchSide.HOME);
        int awayScore = scoreOf(MatchSide.AWAY);
        if (homeScore > awayScore) {
            return MatchSide.HOME;
        }
        return MatchSide.AWAY;
    }

    private boolean isDecidedAfterEqualKicks() {
        boolean haveKickedTheSameTimes = homeKicks.size() == awayKicks.size();
        boolean regularKicksAreOver = homeKicks.size() >= kicksPerSide;
        boolean isNotLevel = scoreOf(MatchSide.HOME) != scoreOf(MatchSide.AWAY);
        return haveKickedTheSameTimes && regularKicksAreOver && isNotLevel;
    }

    private boolean isDecidedBeforeTheRegularKicksEnd() {
        boolean isWithinRegularKicks = homeKicks.size() <= kicksPerSide && awayKicks.size() <= kicksPerSide;
        if (!isWithinRegularKicks) {
            return false;
        }
        int homeScore = scoreOf(MatchSide.HOME);
        int awayScore = scoreOf(MatchSide.AWAY);
        int homeKicksLeft = kicksPerSide - homeKicks.size();
        int awayKicksLeft = kicksPerSide - awayKicks.size();
        boolean homeCannotBeReached = homeScore > awayScore + awayKicksLeft;
        boolean awayCannotBeReached = awayScore > homeScore + homeKicksLeft;
        return homeCannotBeReached || awayCannotBeReached;
    }

    private List<Player> takersOf(MatchSide side) {
        return switch (side) {
            case HOME -> homeTakers;
            case AWAY -> awayTakers;
        };
    }

    private List<Boolean> kicksOf(MatchSide side) {
        return switch (side) {
            case HOME -> homeKicks;
            case AWAY -> awayKicks;
        };
    }

    private void requireNotDecided() {
        if (isDecided()) {
            throw new IllegalStateException("the shootout is decided, no kick is left to take");
        }
    }

    private static List<Boolean> withResult(List<Boolean> kicks, boolean scored) {
        List<Boolean> extended = new ArrayList<>(kicks);
        extended.add(scored);
        return extended;
    }

    private static List<Player> bestShootersFirst(List<Player> players) {
        Comparator<Player> byShooting = Comparator.comparingInt(player -> player.attributes().shooting());
        Comparator<Player> bestFirst = byShooting.reversed();
        return players.stream()
                .sorted(bestFirst)
                .toList();
    }

    private static void requireKicksInTurn(List<Boolean> homeKicks, List<Boolean> awayKicks) {
        int difference = homeKicks.size() - awayKicks.size();
        boolean isInTurn = difference == 0 || difference == 1;
        if (!isInTurn) {
            throw new IllegalArgumentException("the sides kick in turn, home first, but home kicked "
                    + homeKicks.size() + " times and away " + awayKicks.size());
        }
    }
}
