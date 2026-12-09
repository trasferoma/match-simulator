package org.tasktelemetry.matchsimulator.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class DevelopmentTraitsIgnoredByMatchTest {

    private static final long[] SEEDS = {1, 2, 3, 4, 5};
    private static final int RATING = 60;
    private static final int TRAIT_SPREAD = 7;

    private final Team home = TestTeams.team("Home", PlayStyle.BALANCED, RATING);
    private final Team away = TestTeams.team("Away", PlayStyle.BALANCED, RATING);
    private final Team giftedHome = withSpreadTraits(home);
    private final Team giftedAway = withSpreadTraits(away);

    @Test
    void theTeamsWithTraitsDifferFromTheOriginalOnesOnlyByTraits() {
        assertThat(giftedHome).isNotEqualTo(home);
        assertThat(giftedAway).isNotEqualTo(away);
        assertThat(giftedHome.starters()).extracting(Player::name).isEqualTo(names(home.starters()));
        assertThat(giftedHome.starters()).extracting(Player::traits).doesNotContain(DevelopmentTraits.NEUTRAL);
    }

    @Test
    void theSameSeedGivesTheSameSequenceOfEventsWhateverTheTraitsOfThePlayers() {
        for (long seed : SEEDS) {
            List<String> withNeutralTraits = describedEventsOf(home, away, seed);
            List<String> withSpreadTraits = describedEventsOf(giftedHome, giftedAway, seed);

            assertThat(withNeutralTraits).as("seed %d", seed).isNotEmpty();
            assertThat(withSpreadTraits).as("seed %d", seed).isEqualTo(withNeutralTraits);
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

    private Team withSpreadTraits(Team team) {
        List<Player> starters = withSpreadTraits(team.starters(), 0);
        List<Player> bench = withSpreadTraits(team.bench(), team.starters().size());
        return new Team(team.name(), team.style(), starters, bench);
    }

    private List<Player> withSpreadTraits(List<Player> players, int firstIndex) {
        List<Player> gifted = new ArrayList<>();
        for (int index = 0; index < players.size(); index++) {
            DevelopmentTraits traits = spreadTraitsOf(firstIndex + index);
            gifted.add(players.get(index).withTraits(traits));
        }
        return gifted;
    }

    private DevelopmentTraits spreadTraitsOf(int position) {
        int growth = 1 + (position * TRAIT_SPREAD) % DevelopmentTraits.MAX_VALUE;
        int resilience = DevelopmentTraits.MAX_VALUE - (position * TRAIT_SPREAD) % DevelopmentTraits.MAX_VALUE;
        DevelopmentTraits traits = new DevelopmentTraits(growth, resilience);
        return traits.equals(DevelopmentTraits.NEUTRAL) ? new DevelopmentTraits(growth + 1, resilience) : traits;
    }

    private List<String> names(List<Player> players) {
        return players.stream()
                .map(Player::name)
                .toList();
    }
}
