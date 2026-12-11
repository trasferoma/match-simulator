package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ManagementViewTest {

    @Test
    void aViewWithEmptyListsIsAccepted() {
        ManagementView view = view(50, 100, List.of(), List.of());

        assertThat(view.lastClosingLines()).isEmpty();
        assertThat(view.recentLines()).isEmpty();
    }

    @Test
    void aValueOnTheMaximumIsAccepted() {
        ManagementView view = view(100, 100, List.of(), List.of());

        assertThat(view.valuePoints()).isEqualTo(100);
    }

    @Test
    void aValueAboveTheMaximumIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> view(101, 100, List.of(), List.of()))
                .withMessageContaining("value points must be within");
    }

    @Test
    void aNegativeValueIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> view(-1, 100, List.of(), List.of()))
                .withMessageContaining("value points must be within");
    }

    @Test
    void aMaximumThatIsNotPositiveIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> view(0, 0, List.of(), List.of()))
                .withMessageContaining("max points must be positive");
    }

    @Test
    void aNullTextIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementView(null, "valore", 50, 100, "fascia", "obiettivo", "stato",
                        "coppa", "stato coppa", "ultima", List.of(), "precedenti", List.of()))
                .withMessageContaining("title");
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementView("titolo", "valore", 50, 100, "fascia", null, "stato",
                        "coppa", "stato coppa", "ultima", List.of(), "precedenti", List.of()))
                .withMessageContaining("objective line");
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementView("titolo", "valore", 50, 100, "fascia", "obiettivo", null,
                        "coppa", "stato coppa", "ultima", List.of(), "precedenti", List.of()))
                .withMessageContaining("objective status line");
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementView("titolo", "valore", 50, 100, "fascia", "obiettivo", "stato",
                        null, "stato coppa", "ultima", List.of(), "precedenti", List.of()))
                .withMessageContaining("cup objective line");
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementView("titolo", "valore", 50, 100, "fascia", "obiettivo", "stato",
                        "coppa", null, "ultima", List.of(), "precedenti", List.of()))
                .withMessageContaining("cup status line");
    }

    @Test
    void nullListsAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementView("titolo", "valore", 50, 100, "fascia", "obiettivo", "stato",
                        "coppa", "stato coppa", "ultima", null, "precedenti", List.of()))
                .withMessageContaining("last closing lines");
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementView("titolo", "valore", 50, 100, "fascia", "obiettivo", "stato",
                        "coppa", "stato coppa", "ultima", List.of(), "precedenti", null))
                .withMessageContaining("recent lines");
    }

    @Test
    void theListsAreCopied() {
        List<String> lastClosing = new ArrayList<>(List.of("Vittoria contro Parma (2-1): +2,7"));
        List<String> recent = new ArrayList<>(List.of("Pareggio contro Siena (1-1): -0,3"));
        ManagementView view = view(50, 100, lastClosing, recent);

        lastClosing.clear();
        recent.clear();

        assertThat(view.lastClosingLines()).hasSize(1);
        assertThat(view.recentLines()).hasSize(1);
    }

    private static ManagementView view(int valuePoints, int maxPoints, List<String> lastClosingLines,
            List<String> recentLines) {
        return new ManagementView("Dirigenza", "Gradimento: 50 su 100", valuePoints, maxPoints, "Tiepida",
                "Obiettivo", "Stato", "Coppa", "Stato coppa", "Ultime variazioni", lastClosingLines, "Precedenti",
                recentLines);
    }
}
