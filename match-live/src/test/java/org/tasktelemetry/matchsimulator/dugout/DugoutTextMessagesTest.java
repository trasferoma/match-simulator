package org.tasktelemetry.matchsimulator.dugout;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class DugoutTextMessagesTest {

    private static final Object[] NINE_ARGUMENTS = {"1", "2", "3", "4", "5", "6", "7", "8", "9"};

    private final UserMessages italian = UserMessages.italian();

    @Test
    void everyDugoutTextHasItsItalianMessage() {
        for (DugoutText text : DugoutText.values()) {
            assertThat(italian.has(text)).as(text.name()).isTrue();
        }
    }

    @Test
    void everyDugoutTextIsFilledWithoutLeavingPlaceholders() {
        for (DugoutText text : DugoutText.values()) {
            assertThat(italian.text(text, NINE_ARGUMENTS)).as(text.name()).isNotBlank().doesNotContain("{");
        }
    }

    @Test
    void everyAttributeAbbreviationIsThreeCapitalLetters() {
        for (DugoutText text : DugoutText.values()) {
            if (text.name().endsWith("_ABBREVIATION")) {
                assertThat(italian.text(text)).as(text.name()).matches("[A-Z]{3}");
            }
        }
    }
}
