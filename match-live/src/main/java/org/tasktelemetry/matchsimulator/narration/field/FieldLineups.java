package org.tasktelemetry.matchsimulator.narration.field;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

final class FieldLineups {

    private static final List<MatchSide> SIDES = List.of(MatchSide.values());
    private static final List<Role> SECTORS = List.of(Role.values());

    private final Map<MatchSide, List<Slot>> slotsBySide;

    private FieldLineups(Map<MatchSide, List<Slot>> slotsBySide) {
        this.slotsBySide = slotsBySide;
    }

    static FieldLineups startingWith(Team home, Team away) {
        Map<MatchSide, List<Slot>> slots = new EnumMap<>(MatchSide.class);
        slots.put(MatchSide.HOME, startersOf(home));
        slots.put(MatchSide.AWAY, startersOf(away));
        return new FieldLineups(slots);
    }

    static Optional<FieldPlayer> primaryOf(MatchEvent event) {
        Participants participants = event.participants();
        if (participants.primary().isEmpty()) {
            return Optional.empty();
        }
        Player player = participants.primary().orElseThrow();
        MatchSide side = participants.primarySide().orElseThrow();
        FieldPlayer primary = new FieldPlayer(player, side);
        return Optional.of(primary);
    }

    static Optional<FieldPlayer> secondaryOf(MatchEvent event) {
        Participants participants = event.participants();
        if (participants.secondary().isEmpty()) {
            return Optional.empty();
        }
        Player player = participants.secondary().orElseThrow();
        MatchSide side = participants.secondarySide().orElseThrow();
        FieldPlayer secondary = new FieldPlayer(player, side);
        return Optional.of(secondary);
    }

    static FieldPlayer requirePrimary(MatchEvent event) {
        return primaryOf(event).orElseThrow(() -> incoherentEvent(event, "it names no primary player"));
    }

    static FieldPlayer requireSecondary(MatchEvent event) {
        return secondaryOf(event).orElseThrow(() -> incoherentEvent(event, "it names no secondary player"));
    }

    static IllegalArgumentException incoherentEvent(MatchEvent event, String problem) {
        String message = "event " + event.order() + " (" + event.type() + ") is not coherent with the lineups: "
                + problem;
        return new IllegalArgumentException(message);
    }

    FieldLineups after(MatchEvent event) {
        return switch (event.type()) {
            case SUBSTITUTION -> afterSubstitution(event);
            case PLAYER_MOVED -> afterMove(event);
            case INJURY, SECOND_YELLOW_CARD, RED_CARD -> afterRemoval(event);
            default -> afterEventOnThePitch(event);
        };
    }

    List<Player> playersIn(MatchSide side, Role sector) {
        return slotsBySide.get(side).stream()
                .filter(slot -> slot.sector() == sector)
                .map(Slot::player)
                .toList();
    }

    List<FieldPlayer> fieldPlayers() {
        return SIDES.stream()
                .flatMap(side -> fieldPlayersOf(side).stream())
                .toList();
    }

    Optional<Role> sectorOf(FieldPlayer player) {
        return slotsBySide.get(player.side()).stream()
                .filter(slot -> slot.player().equals(player.player()))
                .map(Slot::sector)
                .findFirst();
    }

    boolean isOnPitch(FieldPlayer player) {
        return sectorOf(player).isPresent();
    }

    FieldPlayer requireOnPitch(MatchEvent event, FieldPlayer player) {
        if (!isOnPitch(player)) {
            throw incoherentEvent(event, player.player().name() + " (" + player.side() + ") is not on the pitch");
        }
        return player;
    }

    private static List<Slot> startersOf(Team team) {
        return team.starters().stream()
                .map(starter -> startingSlotOf(team, starter))
                .toList();
    }

    private static Slot startingSlotOf(Team team, Player starter) {
        Role startingSector = team.sectorOfStarter(starter);
        return new Slot(starter, startingSector);
    }

    private List<FieldPlayer> fieldPlayersOf(MatchSide side) {
        return SECTORS.stream()
                .flatMap(sector -> playersIn(side, sector).stream())
                .map(player -> new FieldPlayer(player, side))
                .toList();
    }

    private FieldLineups afterEventOnThePitch(MatchEvent event) {
        for (FieldPlayer named : namedBy(event)) {
            requireOnPitch(event, named);
        }
        return this;
    }

    private FieldLineups afterRemoval(MatchEvent event) {
        FieldPlayer named = requirePrimary(event);
        FieldPlayer removed = requireOnPitch(event, named);
        List<Slot> remaining = slotsWithout(removed);
        return withSlots(removed.side(), remaining);
    }

    private FieldLineups afterMove(MatchEvent event) {
        FieldPlayer named = requirePrimary(event);
        FieldPlayer mover = requireOnPitch(event, named);
        Role sector = lineupSectorOf(event);
        List<Slot> others = slotsWithout(mover);
        Slot movedSlot = new Slot(mover.player(), sector);
        List<Slot> moved = appended(others, movedSlot);
        return withSlots(mover.side(), moved);
    }

    private FieldLineups afterSubstitution(MatchEvent event) {
        FieldPlayer leaving = requirePrimary(event);
        FieldPlayer entering = requireSecondary(event);
        Role sector = lineupSectorOf(event);
        requireNotOnPitch(event, entering);
        List<Slot> slots = slotsBySide.get(entering.side());
        Slot incoming = new Slot(entering.player(), sector);
        List<Slot> substituted = substitute(slots, leaving.player(), incoming);
        return withSlots(entering.side(), substituted);
    }

    private void requireNotOnPitch(MatchEvent event, FieldPlayer player) {
        if (isOnPitch(player)) {
            throw incoherentEvent(event, player.player().name() + " (" + player.side() + ") is already on the pitch");
        }
    }

    private static List<Slot> substitute(List<Slot> slots, Player leaving, Slot incoming) {
        int leavingIndex = indexOf(slots, leaving);
        boolean takesThePlaceOfLeaving = leavingIndex >= 0 && slots.get(leavingIndex).sector() == incoming.sector();
        List<Slot> substituted = new ArrayList<>(slots);
        if (takesThePlaceOfLeaving) {
            substituted.set(leavingIndex, incoming);
            return List.copyOf(substituted);
        }
        List<Slot> withoutLeaving = slots.stream()
                .filter(slot -> !slot.player().equals(leaving))
                .toList();
        return appended(withoutLeaving, incoming);
    }

    private static int indexOf(List<Slot> slots, Player player) {
        for (int index = 0; index < slots.size(); index++) {
            if (slots.get(index).player().equals(player)) {
                return index;
            }
        }
        return -1;
    }

    private static List<Slot> appended(List<Slot> slots, Slot slot) {
        List<Slot> appended = new ArrayList<>(slots);
        appended.add(slot);
        return List.copyOf(appended);
    }

    private List<Slot> slotsWithout(FieldPlayer removed) {
        return slotsBySide.get(removed.side()).stream()
                .filter(slot -> !slot.player().equals(removed.player()))
                .toList();
    }

    private FieldLineups withSlots(MatchSide side, List<Slot> slots) {
        Map<MatchSide, List<Slot>> changed = new EnumMap<>(slotsBySide);
        changed.put(side, slots);
        return new FieldLineups(changed);
    }

    private static List<FieldPlayer> namedBy(MatchEvent event) {
        List<FieldPlayer> named = new ArrayList<>();
        primaryOf(event).ifPresent(named::add);
        secondaryOf(event).ifPresent(named::add);
        return named;
    }

    private static Role lineupSectorOf(MatchEvent event) {
        if (event.detail() instanceof EventDetail.LineupChange change) {
            return change.sector();
        }
        throw incoherentEvent(event, "it must carry the lineup change detail");
    }

    private record Slot(Player player, Role sector) {
    }
}
