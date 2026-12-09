package org.tasktelemetry.matchsimulator.league.presentation;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.message.UserMessages;

final class TraitWording {

    private final UserMessages messages;
    private final TraitLevelProfile levels;

    TraitWording(UserMessages leagueMessages, TraitLevelProfile levels) {
        this.messages = leagueMessages;
        this.levels = levels;
    }

    String growthLineOf(Player player) {
        int growth = player.traits().growth();
        return describe(LeagueText.GROWTH_LINE, growth);
    }

    String resilienceLineOf(Player player) {
        int resilience = player.traits().resilience();
        return describe(LeagueText.RESILIENCE_LINE, resilience);
    }

    private String describe(LeagueText line, int traitValue) {
        TraitLevel level = levels.levelOf(traitValue);
        String levelText = messages.text(level);
        return messages.text(line, levelText);
    }
}
