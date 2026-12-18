package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.message.UserMessages;

final class ArrivedLineMapper {

    private final UserMessages messages;
    private final RoleWording roleWording;
    private final StarRater starRater;
    private final TraitWording traitWording;

    ArrivedLineMapper(UserMessages leagueMessages, RoleWording roleWording, StarRater stars,
            TraitWording traitWording) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
        this.starRater = Objects.requireNonNull(stars, "star rater must not be null");
        this.traitWording = Objects.requireNonNull(traitWording, "trait wording must not be null");
    }

    SeasonEvolutionView.ArrivedLine lineOf(Player player) {
        String roleText = roleWording.describe(player.role());
        String ageText = messages.text(LeagueText.AGE_LINE, player.age());
        int stars = starRater.starsOf(player);
        String starsText = messages.text(LeagueText.ARRIVED_STARS, stars);
        String growthText = traitWording.growthLineOf(player);
        String resilienceText = traitWording.resilienceLineOf(player);
        return new SeasonEvolutionView.ArrivedLine(player.name(), roleText, ageText, starsText, growthText,
                resilienceText);
    }
}
