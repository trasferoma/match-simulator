package org.tasktelemetry.matchsimulator.narration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.SaveQuality;
import org.tasktelemetry.matchsimulator.engine.event.ShotQuality;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;

class PhraseCatalogTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{[A-Za-z]+\\}");
    private static final Set<String> KNOWN_PLACEHOLDERS = Set.of("{player}", "{secondary}", "{minutes}",
            "{team}", "{coach}", "{sector}", "{style}", "{previousStyle}", "{deployment}", "{previousDeployment}", "{winner}", "{shootoutScore}", "{kickNumber}");
    private static final Set<EventType> NAMING_THE_TEAM = EnumSet.of(EventType.GOAL, EventType.MATCH_SUSPENDED,
            EventType.STYLE_CHANGED, EventType.SUBSTITUTION, EventType.PLAYER_MOVED, EventType.INJURY);

    private static final Map<ShotQuality, List<String>> DANGER_LEXICON = Map.of(
            ShotQuality.ATTEMPT, List.of("tentativ", "azzard", "velleit"),
            ShotQuality.HALF_CHANCE, List.of("discret", "mezza occasione", "buona chance"),
            ShotQuality.BIG_CHANCE, List.of("grande occasione", "palla gol", "clamoros"));
    private static final Map<SaveQuality, List<String>> SAVE_LEXICON = Map.of(
            SaveQuality.ROUTINE, List.of("normale", "tranquill", "comod"),
            SaveQuality.DIFFICULT, List.of("difficile", "complicat", "impegnativ"),
            SaveQuality.SPECTACULAR, List.of("prodig", "miracol", "strepitos", "spettacolar"));
    private static final Map<FoulSeverity, List<String>> SEVERITY_LEXICON = Map.of(
            FoulSeverity.LIGHT, List.of("lieve", "legger", "innocu"),
            FoulSeverity.HARD, List.of("duro", "durament", "energic"),
            FoulSeverity.RECKLESS, List.of("imprudent", "avventat", "sconsiderat"));

    private final PhraseCatalog catalog = PhraseCatalog.italian();
    private final PhraseKeys keys = new PhraseKeys();

    @Test
    void everyTypeOfEventHasAnExampleAmongTheProducibleOnes() {
        Set<EventType> covered = ProducibleEvents.all().stream()
                .map(MatchEvent::type)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(EventType.class)));

        assertThat(covered).containsExactlyInAnyOrder(EventType.values());
    }

    @Test
    void everyProducibleEventHasAKeyWithAtLeastOnePhrase() {
        for (MatchEvent event : ProducibleEvents.all()) {
            String key = keys.keyOf(event);

            assertThat(catalog.keys()).as("key of %s", event).contains(key);
            assertThat(catalog.variantsOf(key)).as("variants of %s", key).isNotEmpty();
        }
    }

    @Test
    void everyKeyOfTheCatalogIsUsedByTheNarration() {
        Stream<String> eventKeys = ProducibleEvents.all().stream().map(keys::keyOf);
        Stream<String> highlightKeys = Arrays.stream(GoalHighlight.values()).map(keys::keyOf);
        Stream<String> shootoutEndKey = Stream.of(keys.shootoutEndKey());
        Stream<String> otherKeys = Stream.concat(highlightKeys, shootoutEndKey);
        Set<String> usedKeys = Stream.concat(Stream.concat(eventKeys, otherKeys), deploymentChangeKeys().stream())
                .collect(Collectors.toSet());

        assertThat(catalog.keys()).containsExactlyInAnyOrderElementsOf(usedKeys);
    }

    @Test
    void everyPhraseOfAnEventNamesItsPrimaryPlayerAndItsSecondaryPlayerWhenThereIsOne() {
        for (MatchEvent event : ProducibleEvents.all()) {
            String key = keys.keyOf(event);
            boolean hasPrimary = event.participants().primary().isPresent();
            boolean hasSecondary = event.participants().secondary().isPresent();

            for (String phrase : catalog.variantsOf(key)) {
                assertThat(phrase.contains("{player}")).as("%s names the primary: %s", key, phrase)
                        .isEqualTo(hasPrimary);
                assertThat(phrase.contains("{secondary}")).as("%s names the secondary: %s", key, phrase)
                        .isEqualTo(hasSecondary);
            }
        }
    }

    @Test
    void everyPhraseOfAGoalHighlightNamesTheScorer() {
        for (GoalHighlight highlight : GoalHighlight.values()) {
            String key = keys.keyOf(highlight);

            assertThat(catalog.variantsOf(key)).as(key).allSatisfy(phrase -> assertThat(phrase)
                    .contains("{player}")
                    .doesNotContain("{secondary}"));
        }
    }

    @Test
    void everyPhraseOfTheStoppageAnnouncementHasThePlaceholderOfTheMinutes() {
        assertThat(catalog.variantsOf("STOPPAGE_ANNOUNCED")).isNotEmpty()
                .allSatisfy(phrase -> assertThat(phrase).contains("{minutes}"));
    }

    @Test
    void theMinutesPlaceholderAppearsOnlyInTheStoppageAnnouncement() {
        for (String key : catalog.keys()) {
            boolean carriesMinutes = catalog.variantsOf(key).stream().anyMatch(phrase -> phrase.contains("{minutes}"));

            assertThat(carriesMinutes).as(key).isEqualTo(key.equals("STOPPAGE_ANNOUNCED"));
        }
    }

    @Test
    void everyPhraseOfAnEventThatNamesItsTeamHasTheTeamPlaceholder() {
        Set<String> keysNamingTheTeam = keysNamingTheTeam();

        assertThat(keysNamingTheTeam).isNotEmpty();
        for (String key : keysNamingTheTeam) {
            assertThat(catalog.variantsOf(key)).as(key)
                    .allSatisfy(phrase -> assertThat(phrase).contains("{team}"));
        }
    }

    @Test
    void theTeamPlaceholderAppearsOnlyInEventsThatNameTheirTeam() {
        Set<String> keysNamingTheTeam = keysNamingTheTeam();

        for (String key : catalog.keys()) {
            boolean carriesTeam = catalog.variantsOf(key).stream().anyMatch(phrase -> phrase.contains("{team}"));

            assertThat(carriesTeam).as(key).isEqualTo(keysNamingTheTeam.contains(key));
        }
    }

    @Test
    void everyValidCombinationOfInterventionAndReasonHasItsKeyAndNoOtherCombinationHasOne() {
        Set<String> expectedKeys = InterventionReasons.types().stream()
                .flatMap(type -> InterventionReasons.validFor(type).stream().map(reason -> expectedKey(type, reason)))
                .collect(Collectors.toSet());
        Set<String> interventionKeys = catalog.keys().stream()
                .filter(this::isKeyOfAnIntervention)
                .collect(Collectors.toSet());

        assertThat(interventionKeys).isEqualTo(expectedKeys);
    }

    @Test
    void everyPhraseOfAnInterventionNamesTheTeamAndTheCoach() {
        for (MatchEvent event : interventionEvents()) {
            String key = keys.keyOf(event);

            assertThat(catalog.variantsOf(key)).as(key).isNotEmpty()
                    .allSatisfy(phrase -> assertThat(phrase).contains("{team}", "{coach}"));
        }
    }

    @Test
    void theCoachPlaceholderAppearsOnlyInTheInterventions() {
        Set<String> interventionKeys = interventionEvents().stream()
                .map(keys::keyOf)
                .collect(Collectors.toSet());

        for (String key : catalog.keys()) {
            boolean carriesCoach = catalog.variantsOf(key).stream().anyMatch(phrase -> phrase.contains("{coach}"));

            assertThat(carriesCoach).as(key).isEqualTo(interventionKeys.contains(key));
        }
    }

    @Test
    void theStylePlaceholdersAreInTheStyleChangesAndNowhereElse() {
        for (String key : catalog.keys()) {
            boolean isStyleChange = key.startsWith(EventType.STYLE_CHANGED.name());

            assertThat(catalog.variantsOf(key)).as(key).allSatisfy(phrase -> {
                assertThat(phrase.contains("{style}")).as(phrase).isEqualTo(isStyleChange);
                assertThat(phrase.contains("{previousStyle}")).as(phrase).isEqualTo(isStyleChange);
            });
        }
    }

    @Test
    void theSectorPlaceholderIsInTheLineupChangesExceptWhenTheReasonAlreadyMeansTheGoal() {
        for (MatchEvent event : interventionEvents()) {
            ChangeReason reason = reasonOf(event);
            boolean isLineupChange = event.type() != EventType.STYLE_CHANGED;
            boolean namesTheSector = isLineupChange && !InterventionReasons.impliesTheGoalkeepingSector(reason);
            String key = keys.keyOf(event);

            assertThat(catalog.variantsOf(key)).as(key).allSatisfy(
                    phrase -> assertThat(phrase.contains("{sector}")).as(phrase).isEqualTo(namesTheSector));
        }
    }

    @Test
    void theDeploymentChangeHasAPhraseThatSaysFromWhichModuleToWhich() {
        Set<String> deploymentChangeKeys = deploymentChangeKeys();

        assertThat(deploymentChangeKeys).hasSize(1);
        for (String key : deploymentChangeKeys) {
            assertThat(catalog.variantsOf(key)).as(key).isNotEmpty().allSatisfy(phrase -> assertThat(phrase)
                    .contains("{previousDeployment}", "{deployment}")
                    .doesNotContain("{player}", "{secondary}", "{team}", "{coach}"));
        }
    }

    @Test
    void theDeploymentPlaceholdersAppearOnlyInThePhraseOfTheDeploymentChange() {
        Set<String> deploymentChangeKeys = deploymentChangeKeys();

        for (String key : catalog.keys()) {
            boolean carriesDeployment = catalog.variantsOf(key).stream()
                    .anyMatch(phrase -> phrase.contains("{deployment}") || phrase.contains("{previousDeployment}"));

            assertThat(carriesDeployment).as(key).isEqualTo(deploymentChangeKeys.contains(key));
        }
    }

    @Test
    void noPhraseUsesAPlaceholderOtherThanTheKnownOnes() {
        for (String key : catalog.keys()) {
            for (String phrase : catalog.variantsOf(key)) {
                Matcher matcher = PLACEHOLDER.matcher(phrase);
                while (matcher.find()) {
                    assertThat(KNOWN_PLACEHOLDERS).as("%s: %s", key, phrase).contains(matcher.group());
                }
            }
        }
    }

    @Test
    void theLexiconOfEachShotDangerIsUsedOnlyByTheKeysOfThatDanger() {
        assertLexicon(ShotQuality.class, DANGER_LEXICON);
    }

    @Test
    void theLexiconOfEachSaveDifficultyIsUsedOnlyByTheKeysOfThatDifficulty() {
        assertLexicon(SaveQuality.class, SAVE_LEXICON);
    }

    @Test
    void theLexiconOfEachFoulSeverityIsUsedOnlyByTheKeysOfThatSeverity() {
        assertLexicon(FoulSeverity.class, SEVERITY_LEXICON);
    }

    @Test
    void everyQualityHasALexiconAndEveryLexiconWordIsLowerCase() {
        assertThat(DANGER_LEXICON.keySet()).containsExactlyInAnyOrder(ShotQuality.values());
        assertThat(SAVE_LEXICON.keySet()).containsExactlyInAnyOrder(SaveQuality.values());
        assertThat(SEVERITY_LEXICON.keySet()).containsExactlyInAnyOrder(FoulSeverity.values());
        Stream.of(DANGER_LEXICON, SAVE_LEXICON, SEVERITY_LEXICON)
                .flatMap(lexicon -> lexicon.values().stream())
                .flatMap(List::stream)
                .forEach(word -> assertThat(word).isEqualTo(word.toLowerCase()));
    }

    @Test
    void theFileIsReadAsUtf8AndKeepsTheAccentedLetters() {
        List<String> phrases = catalog.keys().stream()
                .flatMap(key -> catalog.variantsOf(key).stream())
                .toList();

        assertThat(phrases).anyMatch(phrase -> phrase.contains("è"));
        assertThat(phrases).anyMatch(phrase -> phrase.contains("à"));
        assertThat(phrases).noneMatch(phrase -> phrase.contains("�") || phrase.contains("Ã"));
    }

    @Test
    void variantsAreSeparatedByABarTrimmedAndKeptInTheOrderOfTheFile() throws IOException {
        String content = "A.KEY = first phrase | \\\n    second phrase |third\nB.KEY = only one\n";

        PhraseCatalog custom = PhraseCatalog.read(new StringReader(content));

        assertThat(custom.variantsOf("A.KEY")).containsExactly("first phrase", "second phrase", "third");
        assertThat(custom.variantsOf("B.KEY")).containsExactly("only one");
        assertThat(custom.keys()).containsExactly("A.KEY", "B.KEY");
    }

    @Test
    void aKeyWithoutPhraseIsReportedByName() {
        assertThatThrownBy(() -> catalog.variantsOf("NO.SUCH.KEY"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("NO.SUCH.KEY");
    }

    @Test
    void aBlankVariantIsRejected() {
        assertThatThrownBy(() -> PhraseCatalog.read(new StringReader("A.KEY = first | | third\n")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("A.KEY");
    }

    @Test
    void aKeyWithoutVariantsIsRejected() {
        assertThatThrownBy(() -> new PhraseCatalog(Map.of("A.KEY", List.of())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("A.KEY");
    }

    private Set<String> deploymentChangeKeys() {
        return ProducibleEvents.all().stream()
                .map(keys::deploymentChangeKeyOf)
                .flatMap(Optional::stream)
                .collect(Collectors.toSet());
    }

    private List<MatchEvent> interventionEvents() {
        return ProducibleEvents.all().stream()
                .filter(event -> InterventionReasons.types().contains(event.type()))
                .toList();
    }

    private ChangeReason reasonOf(MatchEvent event) {
        return switch (event.detail()) {
            case EventDetail.StyleChange change -> change.reason();
            case EventDetail.LineupChange change -> change.reason();
            default -> throw new IllegalArgumentException("not an intervention: " + event);
        };
    }

    private String expectedKey(EventType type, ChangeReason reason) {
        String withReason = type.name() + "." + reason.name();
        return type == EventType.SUBSTITUTION ? withReason + ".WITH_SECONDARY" : withReason;
    }

    private boolean isKeyOfAnIntervention(String key) {
        return InterventionReasons.types().stream().anyMatch(type -> key.startsWith(type.name() + "."));
    }

    private Set<String> keysNamingTheTeam() {
        return ProducibleEvents.all().stream()
                .filter(event -> NAMING_THE_TEAM.contains(event.type()))
                .map(keys::keyOf)
                .collect(Collectors.toSet());
    }

    private <E extends Enum<E>> void assertLexicon(Class<E> quality, Map<E, List<String>> lexicon) {
        String injuryPrefix = EventType.INJURY.name() + ".";
        for (String key : catalog.keys()) {
            if (FoulSeverity.class.equals(quality) && key.startsWith(injuryPrefix)) {
                continue;
            }
            Set<String> segments = Set.of(key.split("\\."));
            E keyValue = Arrays.stream(quality.getEnumConstants())
                    .filter(value -> segments.contains(value.name()))
                    .findFirst()
                    .orElse(null);
            for (String phrase : catalog.variantsOf(key)) {
                for (E value : quality.getEnumConstants()) {
                    boolean usesTheLexicon = usesAnyWordOf(phrase, lexicon.get(value));
                    if (value == keyValue) {
                        assertThat(usesTheLexicon).as("%s must say %s: %s", key, value, phrase).isTrue();
                    } else {
                        assertThat(usesTheLexicon).as("%s must not use the words of %s: %s", key, value, phrase)
                                .isFalse();
                    }
                }
            }
        }
    }

    private boolean usesAnyWordOf(String phrase, List<String> words) {
        String lowerCase = phrase.toLowerCase();
        return words.stream().anyMatch(word -> Pattern.compile("\\b" + Pattern.quote(word)).matcher(lowerCase).find());
    }
}
