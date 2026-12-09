package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.Comparator;
import java.util.List;

import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;

final class RememberedLineups {

    private static final int REQUIRED_RESERVES = 4;

    private RememberedLineups() {
    }

    static LineupDraft completeFourFourTwo(Squad squad) {
        Formation fourFourTwo = new Formation(4, 4, 2, 0);
        LineupDraft draft = LineupDraft.empty(fourFourTwo, REQUIRED_RESERVES);
        draft = withLetters(draft, squad, Role.GOALKEEPER, 1, LineupLetter.GOALKEEPER);
        draft = withLetters(draft, squad, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        draft = withLetters(draft, squad, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        draft = withLetters(draft, squad, Role.FORWARD, 2, LineupLetter.FORWARD);
        return RosterSquads.withReserves(draft, squad, REQUIRED_RESERVES);
    }

    static LineupDraft ofThePlayersAvailableIn(Squad squad, List<Player> unavailable) {
        List<Player> available = squad.players().stream()
                .filter(player -> !unavailable.contains(player))
                .toList();
        Formation fourFourTwo = new Formation(4, 4, 2, 0);
        LineupDraft draft = LineupDraft.empty(fourFourTwo, REQUIRED_RESERVES);
        draft = withAvailable(draft, available, Role.GOALKEEPER, 1, LineupLetter.GOALKEEPER);
        draft = withAvailable(draft, available, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        draft = withAvailable(draft, available, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        draft = withAvailable(draft, available, Role.FORWARD, 2, LineupLetter.FORWARD);
        return withReservesAmong(draft, available);
    }

    private static LineupDraft withReservesAmong(LineupDraft draft, List<Player> available) {
        List<Player> unlettered = available.stream()
                .filter(player -> draft.letterOf(player).isEmpty())
                .limit(REQUIRED_RESERVES)
                .toList();
        LineupDraft updated = draft;
        for (Player player : unlettered) {
            updated = updated.withLetter(player, LineupLetter.RESERVE);
        }
        return updated;
    }

    private static LineupDraft withAvailable(
            LineupDraft draft, List<Player> available, Role role, int count, LineupLetter letter) {
        Comparator<Player> inTheRoleFirst = Comparator.comparing(player -> player.role() != role);
        List<Player> chosen = available.stream()
                .filter(player -> draft.letterOf(player).isEmpty())
                .sorted(inTheRoleFirst)
                .limit(count)
                .toList();
        LineupDraft updated = draft;
        for (Player player : chosen) {
            updated = updated.withLetter(player, letter);
        }
        return updated;
    }

    private static LineupDraft withLetters(LineupDraft draft, Squad squad, Role role, int count, LineupLetter letter) {
        LineupDraft updated = draft;
        for (int number = 1; number <= count; number++) {
            Player player = RosterSquads.player(squad, role, number);
            updated = updated.withLetter(player, letter);
        }
        return updated;
    }
}
