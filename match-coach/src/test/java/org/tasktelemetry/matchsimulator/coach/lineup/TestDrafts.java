package org.tasktelemetry.matchsimulator.coach.lineup;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

final class TestDrafts {

    static final int RESERVES = 4;

    private TestDrafts() {
    }

    static LineupDraft naturalDraft(List<Player> players, Formation formation) {
        LineupDraft draft = LineupDraft.empty(formation, RESERVES);
        List<Player> starters = new ArrayList<>();
        for (Role role : Role.values()) {
            List<Player> inRole = players.stream()
                    .filter(player -> player.role() == role)
                    .limit(formation.playersIn(role))
                    .toList();
            starters.addAll(inRole);
            for (Player player : inRole) {
                draft = draft.withLetter(player, letterOf(role));
            }
        }
        List<Player> reserves = players.stream()
                .filter(player -> !starters.contains(player))
                .limit(RESERVES)
                .toList();
        for (Player reserve : reserves) {
            draft = draft.withLetter(reserve, LineupLetter.RESERVE);
        }
        return draft;
    }

    static LineupLetter letterOf(Role role) {
        return switch (role) {
            case GOALKEEPER -> LineupLetter.GOALKEEPER;
            case DEFENDER -> LineupLetter.DEFENDER;
            case MIDFIELDER -> LineupLetter.MIDFIELDER;
            case FORWARD -> LineupLetter.FORWARD;
        };
    }
}
