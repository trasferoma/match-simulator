package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class LeadersViewsTest {

    private static final LeaderLineView LINE = new LeaderLineView("1°", "Rossi", "Reds", "3 gol in 4 partite", true);

    @Test
    void aLeaderLineRejectsNullTexts() {
        assertThatNullPointerException()
                .isThrownBy(() -> new LeaderLineView(null, "Rossi", "Reds", "figure", false));
        assertThatNullPointerException()
                .isThrownBy(() -> new LeaderLineView("1°", null, "Reds", "figure", false));
        assertThatNullPointerException()
                .isThrownBy(() -> new LeaderLineView("1°", "Rossi", null, "figure", false));
        assertThatNullPointerException()
                .isThrownBy(() -> new LeaderLineView("1°", "Rossi", "Reds", null, false));
    }

    @Test
    void aGroupViewRejectsNullTextsAndNullLists() {
        assertThatNullPointerException().isThrownBy(() -> groupView(null, List.of(), List.of()));
        assertThatNullPointerException().isThrownBy(() -> groupView("Serie A", null, List.of()));
        assertThatNullPointerException().isThrownBy(() -> groupView("Serie A", List.of(), null));
    }

    @Test
    void aGroupViewKeepsACopyOfItsLines() {
        List<LeaderLineView> scorers = new ArrayList<>(List.of(LINE));
        List<LeaderLineView> goalkeepers = new ArrayList<>(List.of(LINE));
        LeadersGroupView view = groupView("Serie A", scorers, goalkeepers);

        scorers.clear();
        goalkeepers.clear();

        assertThat(view.scorerLines()).containsExactly(LINE);
        assertThat(view.goalkeeperLines()).containsExactly(LINE);
        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> view.scorerLines().add(LINE));
    }

    @Test
    void aBoardRejectsANullListOfGroups() {
        assertThatNullPointerException().isThrownBy(() -> new LeadersBoardView(null, 0));
    }

    @Test
    void aBoardKeepsACopyOfItsGroups() {
        List<LeadersGroupView> groups = new ArrayList<>(List.of(groupView("Serie A", List.of(), List.of())));
        LeadersBoardView board = new LeadersBoardView(groups, 0);

        groups.clear();

        assertThat(board.groups()).hasSize(1);
    }

    @Test
    void theUserGroupIndexMustBeWithinTheGroups() {
        List<LeadersGroupView> groups = List.of(groupView("Serie A", List.of(), List.of()));

        assertThatIllegalArgumentException().isThrownBy(() -> new LeadersBoardView(groups, -1));
        assertThatIllegalArgumentException().isThrownBy(() -> new LeadersBoardView(groups, 1));
        assertThat(new LeadersBoardView(groups, 0).userGroupIndex()).isZero();
    }

    private static LeadersGroupView groupView(String title, List<LeaderLineView> scorers,
            List<LeaderLineView> goalkeepers) {
        return new LeadersGroupView(title, "Cannonieri", scorers, "", "Portieri", goalkeepers, "");
    }
}
