package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk;
import org.tasktelemetry.matchsimulator.message.UserMessages;

final class StyleOptionDescriber {

    private final UserMessages leagueMessages;
    private final UserMessages liveMessages;

    StyleOptionDescriber(UserMessages leagueMessages, UserMessages liveMessages) {
        this.leagueMessages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.liveMessages = Objects.requireNonNull(liveMessages, "live messages must not be null");
    }

    List<StyleOptionView> describe(LineupDesk desk) {
        int optionCount = desk.styleOptions().size();
        return IntStream.range(0, optionCount)
                .mapToObj(index -> describeOptionAt(desk, index))
                .toList();
    }

    private StyleOptionView describeOptionAt(LineupDesk desk, int index) {
        Optional<PlayStyle> style = desk.styleOptions().get(index);
        String label = style
                .map(this::describeStyle)
                .orElseGet(this::describeAutomatic);
        boolean selected = index == desk.styleIndex();
        return new StyleOptionView(index, label, selected);
    }

    private String describeStyle(PlayStyle style) {
        String word = liveMessages.text(style);
        return capitalized(word);
    }

    private String describeAutomatic() {
        return leagueMessages.text(LeagueText.STYLE_AUTOMATIC);
    }

    private String capitalized(String word) {
        String first = word.substring(0, 1).toUpperCase(Locale.ITALIAN);
        return first + word.substring(1);
    }
}
