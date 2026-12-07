package org.tasktelemetry.matchsimulator.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class AgeIgnoredByMatchTest {

    private static final long[] SEEDS = {1, 2, 3, 4, 5};
    private static final int RATING = 60;

    private final Team home = TestTeams.team("Home", PlayStyle.BALANCED, RATING);
    private final Team away = TestTeams.team("Away", PlayStyle.BALANCED, RATING);
    private final Team agedHome = withSpreadAges(home);
    private final Team agedAway = withSpreadAges(away);

    @Test
    void theAgedTeamsDifferFromTheOriginalOnesOnlyByAge() {
        assertThat(agedHome).isNotEqualTo(home);
        assertThat(agedAway).isNotEqualTo(away);
        assertThat(agedHome.starters()).extracting(Player::name).isEqualTo(names(home.starters()));
        assertThat(agedHome.starters()).extracting(Player::age).doesNotContain(Player.DEFAULT_AGE);
    }

    @Test
    void theSameSeedGivesTheSameSequenceOfEventsWhateverTheAgesOfThePlayers() {
        for (long seed : SEEDS) {
            List<String> withDefaultAges = describedEventsOf(home, away, seed);
            List<String> withSpreadAges = describedEventsOf(agedHome, agedAway, seed);

            assertThat(withDefaultAges).as("seed %d", seed).isNotEmpty();
            assertThat(withSpreadAges).as("seed %d", seed).isEqualTo(withDefaultAges);
        }
    }

    private List<String> describedEventsOf(Team homeTeam, Team awayTeam, long seed) {
        Match match = new MatchEngine(EngineConfig.defaults()).start(homeTeam, awayTeam, seed);
        while (!match.isFinished()) {
            match.step();
        }
        List<MatchEvent> events = match.events();
        return events.stream()
                .map(this::describe)
                .toList();
    }

    private String describe(MatchEvent event) {
        Participants participants = event.participants();
        String primary = describePlayer(participants.primary());
        String secondary = describePlayer(participants.secondary());
        return event.order() + "|" + event.time() + "|" + event.type() + "|" + event.side() + "|" + primary + "|"
                + secondary;
    }

    private String describePlayer(Optional<Player> player) {
        return player.map(found -> found.name() + "/" + found.role()).orElse("-");
    }

    private Team withSpreadAges(Team team) {
        List<Player> starters = withSpreadAges(team.starters(), 0);
        List<Player> bench = withSpreadAges(team.bench(), team.starters().size());
        return new Team(team.name(), team.style(), starters, bench);
    }

    private List<Player> withSpreadAges(List<Player> players, int firstIndex) {
        int distinctAges = Player.MAX_AGE - Player.MIN_AGE + 1;
        List<Player> aged = new ArrayList<>();
        for (int index = 0; index < players.size(); index++) {
            Player player = players.get(index);
            int age = Player.MIN_AGE + (firstIndex + index) % distinctAges;
            int differentFromDefault = age == Player.DEFAULT_AGE ? age + 1 : age;
            aged.add(new Player(player.name(), player.role(), differentFromDefault, player.attributes()));
        }
        return aged;
    }

    private List<String> names(List<Player> players) {
        return players.stream()
                .map(Player::name)
                .toList();
    }
}
