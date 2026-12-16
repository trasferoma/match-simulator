package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

final class TalliedPlayersFinder {

    List<TalliedPlayer> findIn(TallyLedger ledger, LeagueGroup group) {
        List<TalliedPlayer> found = new ArrayList<>();
        for (LeagueTeam team : group.teams()) {
            List<TalliedPlayer> ofTheTeam = talliedPlayersOf(ledger, team);
            found.addAll(ofTheTeam);
        }
        return found;
    }

    private List<TalliedPlayer> talliedPlayersOf(TallyLedger ledger, LeagueTeam team) {
        List<TalliedPlayer> found = new ArrayList<>();
        List<Player> players = team.squad().players();
        List<PlayerId> ids = team.playerIds();
        for (int position = 0; position < players.size(); position++) {
            PlayerId id = ids.get(position);
            Optional<SeasonTally> tally = ledger.tallyOf(id);
            if (tally.isPresent()) {
                Player player = players.get(position);
                PlayerKey key = new PlayerKey(team.name(), player.name());
                TalliedPlayer tallied = new TalliedPlayer(id, key, tally.get());
                found.add(tallied);
            }
        }
        return found;
    }
}
