package org.tasktelemetry.matchsimulator.coach.lineup;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

final class DraftTeamBuilder {

    public Team build(Squad squad, List<Player> unavailable, LineupDraft draft, PlayStyle style) {
        requireComplete(draft);
        requireOnlyPlayersOf(squad, draft);
        requireNoneUnavailable(unavailable, draft);
        List<Player> starters = listPlayersWith(squad, draft, this::isStarterLetter);
        List<Player> bench = listPlayersWith(squad, draft, this::isReserveLetter);
        Map<Player, Role> startingSectors = mapOutOfPositionSectors(starters, draft);
        return new Team(squad.name(), style, starters, bench, startingSectors);
    }

    private void requireComplete(LineupDraft draft) {
        if (!draft.isComplete()) {
            throw new IllegalArgumentException("the lineup draft is not complete: it needs exactly the starters of "
                    + draft.formation().label() + " and exactly " + draft.requiredReserves() + " reserves");
        }
    }

    private void requireOnlyPlayersOf(Squad squad, LineupDraft draft) {
        List<String> strangers = draft.letters().keySet().stream()
                .filter(player -> !squad.players().contains(player))
                .map(Player::name)
                .toList();
        if (!strangers.isEmpty()) {
            throw new IllegalArgumentException("the lineup draft gives letters to players outside the squad "
                    + squad.name() + ": " + String.join(", ", strangers));
        }
    }

    private void requireNoneUnavailable(List<Player> unavailable, LineupDraft draft) {
        List<String> absentees = draft.letters().keySet().stream()
                .filter(unavailable::contains)
                .map(Player::name)
                .toList();
        if (!absentees.isEmpty()) {
            throw new IllegalArgumentException("the lineup draft gives letters to unavailable players: "
                    + String.join(", ", absentees));
        }
    }

    private List<Player> listPlayersWith(Squad squad, LineupDraft draft, Predicate<LineupLetter> kind) {
        return squad.players().stream()
                .filter(player -> draft.letterOf(player).filter(kind).isPresent())
                .toList();
    }

    private Map<Player, Role> mapOutOfPositionSectors(List<Player> starters, LineupDraft draft) {
        Map<Player, Role> sectors = new LinkedHashMap<>();
        for (Player starter : starters) {
            if (draft.isOutOfPosition(starter)) {
                Role sector = draft.letters().get(starter).role().orElseThrow();
                sectors.put(starter, sector);
            }
        }
        return sectors;
    }

    private boolean isStarterLetter(LineupLetter letter) {
        return letter != LineupLetter.RESERVE;
    }

    private boolean isReserveLetter(LineupLetter letter) {
        return letter == LineupLetter.RESERVE;
    }
}
