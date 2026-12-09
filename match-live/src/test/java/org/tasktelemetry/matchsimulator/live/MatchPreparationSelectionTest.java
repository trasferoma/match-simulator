package org.tasktelemetry.matchsimulator.live;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.lineup.LineupChoice;
import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class MatchPreparationSelectionTest {

    private static final int RATING = 60;
    private static final int RESERVES = 4;

    private final CoachConfig coachConfig = CoachConfig.defaults();
    private final LineupChoice lineupChoice = new LineupChoice(coachConfig);
    private final MatchPreparation preparation = new MatchPreparation(lineupChoice, coachConfig);
    private final Squad home = squad("Casa");
    private final Squad away = squad("Ospite");

    @Test
    void anUnavailablePlayerIsNeitherStarterNorReserve() {
        Player absent = home.players().get(2);
        SideSelection homeSelection = SideSelection.of(List.of(absent));

        PreparedMatch prepared = preparation.prepare(home, away, homeSelection, SideSelection.free());

        assertThat(prepared.home().starters()).doesNotContain(absent);
        assertThat(prepared.home().bench()).doesNotContain(absent);
    }

    @Test
    void theDraftOfTheUserGivesTheTeamOfTheDraft() {
        List<Player> starters = naturalStarters(home);
        List<Player> reserves = reservesAfter(home, starters);
        LineupDraft draft = draftOf(starters, reserves);
        SideSelection homeSelection = SideSelection.chosen(List.of(), draft);

        PreparedMatch prepared = preparation.prepare(home, away, homeSelection, SideSelection.free());

        assertThat(prepared.home().starters()).containsExactlyInAnyOrderElementsOf(starters);
        assertThat(prepared.home().bench()).containsExactlyElementsOf(reserves);
    }

    @Test
    void theSelectionOfASideDoesNotChangeTheOtherSide() {
        Player absent = home.players().get(2);
        SideSelection homeSelection = SideSelection.of(List.of(absent));

        PreparedMatch withSelection = preparation.prepare(home, away, homeSelection, SideSelection.free());
        PreparedMatch free = preparation.prepare(home, away);

        assertThat(withSelection.away()).isEqualTo(free.away());
    }

    @Test
    void theTwoArgumentPreparationIsThePreparationWithFreeSelections() {
        PreparedMatch plain = preparation.prepare(home, away);
        PreparedMatch free = preparation.prepare(home, away, SideSelection.free(), SideSelection.free());

        assertThat(plain.home()).isEqualTo(free.home());
        assertThat(plain.away()).isEqualTo(free.away());
        assertThat(plain.home()).isEqualTo(lineupChoice.decide(home, away, MatchSide.HOME).team());
    }

    private LineupDraft draftOf(List<Player> starters, List<Player> reserves) {
        Formation formation = fourFourTwo();
        LineupDraft draft = LineupDraft.empty(formation, RESERVES);
        for (Player starter : starters) {
            draft = draft.withLetter(starter, letterOf(starter.role()));
        }
        for (Player reserve : reserves) {
            draft = draft.withLetter(reserve, LineupLetter.RESERVE);
        }
        return draft;
    }

    private Formation fourFourTwo() {
        return coachConfig.formations().formations().stream()
                .filter(formation -> formation.label().equals("4-4-2"))
                .findFirst()
                .orElseThrow();
    }

    private LineupLetter letterOf(Role role) {
        return switch (role) {
            case GOALKEEPER -> LineupLetter.GOALKEEPER;
            case DEFENDER -> LineupLetter.DEFENDER;
            case MIDFIELDER -> LineupLetter.MIDFIELDER;
            case FORWARD -> LineupLetter.FORWARD;
        };
    }

    private List<Player> naturalStarters(Squad squad) {
        Formation formation = fourFourTwo();
        List<Player> starters = new ArrayList<>();
        for (Role role : Role.values()) {
            List<Player> inRole = squad.players().stream()
                    .filter(player -> player.role() == role)
                    .limit(formation.playersIn(role))
                    .toList();
            starters.addAll(inRole);
        }
        return starters;
    }

    private List<Player> reservesAfter(Squad squad, List<Player> starters) {
        return squad.players().stream()
                .filter(player -> !starters.contains(player))
                .limit(RESERVES)
                .toList();
    }

    private Squad squad(String name) {
        List<Player> players = new ArrayList<>();
        players.addAll(group(name, Role.GOALKEEPER, 2));
        players.addAll(group(name, Role.DEFENDER, 6));
        players.addAll(group(name, Role.MIDFIELDER, 6));
        players.addAll(group(name, Role.FORWARD, 4));
        CoachProfile coach = new CoachProfile("Coach " + name, new CoachAttributes(50));
        return new Squad(name, coach, players);
    }

    private List<Player> group(String squadName, Role role, int count) {
        List<Player> players = new ArrayList<>();
        for (int index = 1; index <= count; index++) {
            PlayerAttributes attributes = new PlayerAttributes(RATING, RATING, RATING, RATING, RATING, RATING,
                    RATING, RATING, 50);
            String playerName = squadName + " " + role + " " + index;
            players.add(new Player(playerName, role, Player.DEFAULT_AGE, attributes));
        }
        return players;
    }
}
