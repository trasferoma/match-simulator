package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk;
import org.tasktelemetry.matchsimulator.message.UserMessages;

final class SquadGroupDescriber {

    private static final String NO_TEXT = "";

    private final UserMessages leagueMessages;
    private final UserMessages liveMessages;
    private final RoleWording roleWording;
    private final StarRater starRater;
    private final DepartmentTitles departmentTitles;

    SquadGroupDescriber(
            UserMessages leagueMessages, UserMessages liveMessages, RoleWording roleWording, StarRater starRater) {
        this.leagueMessages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.liveMessages = Objects.requireNonNull(liveMessages, "live messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
        this.starRater = Objects.requireNonNull(starRater, "star rater must not be null");
        this.departmentTitles = new DepartmentTitles(leagueMessages);
    }

    List<SquadGroupView> byDecreasingStars(LineupDesk desk, Function<Player, String> unavailableStatusOf) {
        return byDecreasingStars(desk, unavailableStatusOf, player -> NO_TEXT);
    }

    List<SquadGroupView> byDecreasingStars(
            LineupDesk desk, Function<Player, String> unavailableStatusOf, Function<Player, String> contractMarkOf) {
        List<SquadEntry> entries = describeEntries(desk, unavailableStatusOf, contractMarkOf);
        return groupByDecreasingStars(entries);
    }

    List<SquadGroupView> byDecreasingStarsAllAvailable(List<Player> roster) {
        List<SquadEntry> entries = describeAvailableEntries(roster);
        return groupByDecreasingStars(entries);
    }

    String symbolOf(LineupLetter letter) {
        return liveMessages.text(letter);
    }

    private List<SquadEntry> describeEntries(
            LineupDesk desk, Function<Player, String> unavailableStatusOf, Function<Player, String> contractMarkOf) {
        int playerCount = desk.matchSquad().squad().players().size();
        return IntStream.range(0, playerCount)
                .mapToObj(index -> describeEntryAt(desk, index, unavailableStatusOf, contractMarkOf))
                .toList();
    }

    private List<SquadEntry> describeAvailableEntries(List<Player> roster) {
        return IntStream.range(0, roster.size())
                .mapToObj(index -> describeAvailableEntryAt(roster, index))
                .toList();
    }

    private SquadEntry describeAvailableEntryAt(List<Player> roster, int index) {
        Player player = roster.get(index);
        String roleLabel = roleWording.describe(player.role());
        int stars = starRater.starsOf(player);
        SquadPlayerView view = new SquadPlayerView(index, player.name(), roleLabel, stars, NO_TEXT, false, NO_TEXT,
                true, false).withRoleSymbol(roleSymbolOf(player));
        double rating = starRater.ratingOf(player);
        return new SquadEntry(player.role(), rating, view);
    }

    private List<SquadGroupView> groupByDecreasingStars(List<SquadEntry> entries) {
        Comparator<SquadEntry> byRatingDescending = Comparator.comparingDouble(SquadEntry::rating).reversed();
        List<SquadEntry> sorted = entries.stream()
                .sorted(byRatingDescending)
                .toList();
        return groupByRole(sorted);
    }

    private SquadEntry describeEntryAt(
            LineupDesk desk, int index, Function<Player, String> unavailableStatusOf,
            Function<Player, String> contractMarkOf) {
        Player player = desk.playerAt(index);
        LineupDraft draft = desk.draft();
        String roleLabel = roleWording.describe(player.role());
        int stars = starRater.starsOf(player);
        String letter = describeLetterOf(draft, player);
        boolean outOfPosition = draft.isOutOfPosition(player);
        boolean unavailable = desk.isUnavailable(player);
        boolean youth = desk.isYouth(player);
        String statusLabel = describeStatus(player, unavailable, youth, unavailableStatusOf);
        String contractMark = contractMarkOf.apply(player);
        SquadPlayerView view = new SquadPlayerView(index, player.name(), roleLabel, stars, letter, outOfPosition,
                statusLabel, !unavailable, youth, contractMark).withRoleSymbol(roleSymbolOf(player));
        double rating = starRater.ratingOf(player);
        return new SquadEntry(player.role(), rating, view);
    }

    private String roleSymbolOf(Player player) {
        return symbolOf(LineupLetter.of(player.role()));
    }

    private String describeLetterOf(LineupDraft draft, Player player) {
        return draft.letterOf(player)
                .map(this::symbolOf)
                .orElse(NO_TEXT);
    }

    private String describeStatus(
            Player player, boolean unavailable, boolean youth, Function<Player, String> unavailableStatusOf) {
        if (unavailable) {
            return unavailableStatusOf.apply(player);
        }
        if (youth) {
            return leagueMessages.text(LeagueText.YOUTH_STATUS);
        }
        return NO_TEXT;
    }

    private List<SquadGroupView> groupByRole(List<SquadEntry> entries) {
        return Arrays.stream(Role.values())
                .map(role -> describeGroup(role, entries))
                .filter(group -> !group.players().isEmpty())
                .toList();
    }

    private SquadGroupView describeGroup(Role role, List<SquadEntry> entries) {
        String title = departmentTitleOf(role);
        List<SquadPlayerView> players = entries.stream()
                .filter(entry -> entry.role() == role)
                .map(SquadEntry::view)
                .toList();
        return new SquadGroupView(title, players);
    }

    String departmentTitleOf(Role role) {
        return departmentTitles.titleOf(role);
    }

    private record SquadEntry(Role role, double rating, SquadPlayerView view) {
    }
}
