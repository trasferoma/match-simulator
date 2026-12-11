package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.message.UserMessages;

final class DepartmentTitles {

    private final UserMessages leagueMessages;

    DepartmentTitles(UserMessages leagueMessages) {
        this.leagueMessages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
    }

    String titleOf(Role role) {
        LeagueText titleText = titleTextOf(role);
        return leagueMessages.text(titleText);
    }

    private LeagueText titleTextOf(Role role) {
        return switch (role) {
            case GOALKEEPER -> LeagueText.GOALKEEPERS_TITLE;
            case DEFENDER -> LeagueText.DEFENDERS_TITLE;
            case MIDFIELDER -> LeagueText.MIDFIELDERS_TITLE;
            case FORWARD -> LeagueText.FORWARDS_TITLE;
        };
    }
}
