package org.tasktelemetry.matchsimulator.league.availability;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.Season;

public final class UserLineupReadiness {

    public boolean isReady(Season season, MatchSquad matchSquad) {
        Optional<LineupDraft> ready = readyLineupOf(season, matchSquad);
        return ready.isPresent();
    }

    public Optional<LineupDraft> readyLineupOf(Season season, MatchSquad matchSquad) {
        Optional<LineupDraft> playable = playableLineupOf(season, matchSquad);
        return playable.filter(LineupDraft::isComplete);
    }

    public Optional<LineupDraft> playableLineupOf(Season season, MatchSquad matchSquad) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(matchSquad, "match squad must not be null");
        Optional<LineupDraft> remembered = season.userLineup();
        return remembered.map(draft -> withoutLettersOfPlayersWithoutAPlace(draft, matchSquad));
    }

    private LineupDraft withoutLettersOfPlayersWithoutAPlace(LineupDraft draft, MatchSquad matchSquad) {
        List<Player> withoutAPlace = playersWithoutAPlace(draft, matchSquad);
        return draft.without(withoutAPlace);
    }

    private List<Player> playersWithoutAPlace(LineupDraft draft, MatchSquad matchSquad) {
        List<Player> inTheSquad = matchSquad.squad().players();
        List<Player> unavailable = matchSquad.unavailable();
        return draft.letters().keySet().stream()
                .filter(player -> unavailable.contains(player) || !inTheSquad.contains(player))
                .toList();
    }
}
