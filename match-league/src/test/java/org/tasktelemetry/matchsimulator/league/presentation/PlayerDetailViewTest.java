package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class PlayerDetailViewTest {

    private static final PlayerSkillView KEY = new PlayerSkillView("Parate", 70, 100);
    private static final PlayerSkillView OTHER = new PlayerSkillView("Tiro", 30, 100);

    @Test
    void theListsAreCopiedDefensively() {
        List<PlayerSkillView> keySkills = new ArrayList<>(List.of(KEY));
        List<PlayerSkillView> otherSkills = new ArrayList<>(List.of(OTHER));
        PlayerDetailView view = detail(3, keySkills, otherSkills);

        keySkills.clear();
        otherSkills.clear();

        assertThat(view.keySkills()).containsExactly(KEY);
        assertThat(view.otherSkills()).containsExactly(OTHER);
    }

    @Test
    void theKeySkillsAreNeverEmpty() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> detail(3, List.of(), List.of(OTHER)))
                .withMessageContaining("key skills of Rossi must not be empty");
    }

    @Test
    void theOtherSkillsMayBeEmpty() {
        PlayerDetailView view = detail(3, List.of(KEY), List.of());

        assertThat(view.otherSkills()).isEmpty();
    }

    @Test
    void theStarsStayBetweenOneAndTheMaximum() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> detail(0, List.of(KEY), List.of()))
                .withMessageContaining("stars of Rossi must be between 1 and 5, were 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> detail(6, List.of(KEY), List.of()))
                .withMessageContaining("stars of Rossi must be between 1 and 5, were 6");
    }

    @Test
    void aNullFieldIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new PlayerDetailView(null, "portiere", 3, 5,
                "Chiave", List.of(KEY), "Altre", List.of()));
        assertThatNullPointerException().isThrownBy(() -> new PlayerDetailView("Rossi", "portiere", 3, 5,
                "Chiave", null, "Altre", List.of()));
        assertThatNullPointerException().isThrownBy(() -> new PlayerDetailView("Rossi", "portiere", 3, 5,
                "Chiave", List.of(KEY), "Altre", null));
    }

    @Test
    void aNullAgeLineIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new PlayerDetailView("Rossi", "portiere", null, 3, 5,
                "Chiave", List.of(KEY), "Altre", List.of(), ""));
    }

    @Test
    void theOldConstructorsGiveEmptyRatingGrowthAndResilienceLines() {
        PlayerDetailView withoutAge = detail(3, List.of(KEY), List.of());
        PlayerDetailView withStatus = new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                List.of(KEY), "Altre", List.of(), "indisponibile");

        assertThat(withoutAge.ratingLine()).isEmpty();
        assertThat(withoutAge.growthLine()).isEmpty();
        assertThat(withoutAge.resilienceLine()).isEmpty();
        assertThat(withStatus.statusLine()).isEqualTo("indisponibile");
        assertThat(withStatus.ratingLine()).isEmpty();
        assertThat(withStatus.growthLine()).isEmpty();
        assertThat(withStatus.resilienceLine()).isEmpty();
    }

    @Test
    void aNullRatingGrowthOrResilienceLineIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> fullDetail(null, "Talento: alto", "Resilienza: medio"));
        assertThatNullPointerException().isThrownBy(() -> fullDetail("Nessuna pagella", null, "Resilienza: medio"));
        assertThatNullPointerException().isThrownBy(() -> fullDetail("Nessuna pagella", "Talento: alto", null));
    }

    @Test
    void theNewLinesAreKept() {
        PlayerDetailView view = fullDetail("Pagella media 6,4 in 12 partite", "Talento: alto", "Resilienza: medio");

        assertThat(view.ratingLine()).isEqualTo("Pagella media 6,4 in 12 partite");
        assertThat(view.growthLine()).isEqualTo("Talento: alto");
        assertThat(view.resilienceLine()).isEqualTo("Resilienza: medio");
    }

    @Test
    void theOldConstructorsGiveNoPastRatings() {
        PlayerDetailView withoutAge = detail(3, List.of(KEY), List.of());
        PlayerDetailView withStatus = new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                List.of(KEY), "Altre", List.of(), "indisponibile");

        assertThat(withoutAge.pastRatings()).isEqualTo(PastRatingsView.none());
        assertThat(withStatus.pastRatings()).isEqualTo(PastRatingsView.none());
    }

    @Test
    void aNullPastRatingsIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new PlayerDetailView("Rossi", "portiere", "Età: 30 anni",
                3, 5, "Chiave", List.of(KEY), "Altre", List.of(), "", "", "", "", null));
    }

    @Test
    void aSkillValueMustNotExceedTheMaximum() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PlayerSkillView("Tiro", 101, 100))
                .withMessageContaining("value of Tiro must not exceed 100, was 101");
        assertThatNullPointerException().isThrownBy(() -> new PlayerSkillView(null, 1, 100));
    }

    private static PlayerDetailView fullDetail(String ratingLine, String growthLine, String resilienceLine) {
        return new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave", List.of(KEY), "Altre",
                List.of(), "", ratingLine, growthLine, resilienceLine, PastRatingsView.none());
    }

    private static PlayerDetailView detail(int stars, List<PlayerSkillView> keySkills,
            List<PlayerSkillView> otherSkills) {
        return new PlayerDetailView("Rossi", "portiere", stars, 5, "Chiave", keySkills, "Altre", otherSkills);
    }
}
