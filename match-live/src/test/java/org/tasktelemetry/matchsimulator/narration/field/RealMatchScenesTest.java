package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;

class RealMatchScenesTest {

    private static final int PLAYERS_PER_SIDE = 11;

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void thereIsOneSceneBeforeTheKickOffAndOneAfterEveryEvent(long seed) {
        RealMatch realMatch = playRealMatch(seed);

        int sceneCount = realMatch.scenes().size();

        int expectedSceneCount = realMatch.events().size() + 1;
        assertThat(sceneCount).isEqualTo(expectedSceneCount);
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void everyCoordinateOfEverySceneIsOnThePitch(long seed) {
        RealMatch realMatch = playRealMatch(seed);

        for (PitchScene scene : realMatch.scenes()) {
            assertThat(scene.ball().x()).isBetween(0.0, 1.0);
            assertThat(scene.ball().y()).isBetween(0.0, 1.0);
            for (PlayerSpot spot : scene.players()) {
                assertThat(spot.position().x()).isBetween(0.0, 1.0);
                assertThat(spot.position().y()).isBetween(0.0, 1.0);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void everySceneHoldsAtMostElevenPlayersPerSide(long seed) {
        RealMatch realMatch = playRealMatch(seed);

        for (PitchScene scene : realMatch.scenes()) {
            Set<FieldPlayer> inScene = playersOf(scene);
            assertThat(countOfSide(inScene, MatchSide.HOME)).isLessThanOrEqualTo(PLAYERS_PER_SIDE);
            assertThat(countOfSide(inScene, MatchSide.AWAY)).isLessThanOrEqualTo(PLAYERS_PER_SIDE);
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theScenesHoldExactlyThePlayersOnThePitchAccordingToTheEvents(long seed) {
        RealMatch realMatch = playRealMatch(seed);

        List<Set<FieldPlayer>> expectedPlayers = onPitchBeforeAndAfterEachEvent(realMatch);

        for (int index = 0; index < realMatch.scenes().size(); index++) {
            PitchScene scene = realMatch.scenes().get(index);
            Set<FieldPlayer> inScene = playersOf(scene);
            Set<FieldPlayer> onPitch = expectedPlayers.get(index);
            assertThat(inScene).as("players of scene %d", index).isEqualTo(onPitch);
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void theBallHolderIsOnThePitchAndOnTheBall(long seed) {
        RealMatch realMatch = playRealMatch(seed);

        for (PitchScene scene : realMatch.scenes()) {
            Optional<FieldPlayer> holder = scene.holder();
            if (holder.isPresent()) {
                Optional<PitchPoint> holderPosition = scene.positionOf(holder.get());
                assertThat(holderPosition).contains(scene.ball());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 42})
    void everyCompletedPassEndsWithItsReceiverOnThePitchAndOnTheBall(long seed) {
        RealMatch realMatch = playRealMatch(seed);
        List<MatchEvent> passes = realMatch.events().stream()
                .filter(event -> event.type() == EventType.PASS_COMPLETED)
                .toList();

        assertThat(passes).isNotEmpty();
        for (MatchEvent pass : passes) {
            PitchScene sceneAfter = realMatch.sceneAfter(pass);
            FieldPlayer receiver = receiverOf(pass);
            assertThat(playersOf(sceneAfter)).as("scene after pass %d", pass.order()).contains(receiver);
            assertThat(sceneAfter.holder()).as("holder after pass %d", pass.order()).contains(receiver);
        }
    }

    private RealMatch playRealMatch(long seed) {
        Path homeFile = ReferenceChronicle.homeTeamFile();
        Path awayFile = ReferenceChronicle.awayTeamFile();
        List<MatchEvent> events = ReferenceChronicle.play(homeFile, awayFile, seed);
        PreparedMatch match = ReferenceChronicle.prepare(homeFile, awayFile);
        FieldChoreographer choreographer = new FieldChoreographer(ChoreographyConfig.defaults());
        List<PitchScene> scenes = choreographer.scenesOf(match.home(), match.away(), events);
        return new RealMatch(match, events, scenes);
    }

    private List<Set<FieldPlayer>> onPitchBeforeAndAfterEachEvent(RealMatch realMatch) {
        Set<FieldPlayer> onPitch = startersOf(realMatch.match());
        List<Set<FieldPlayer>> history = new ArrayList<>();
        history.add(Set.copyOf(onPitch));
        for (MatchEvent event : realMatch.events()) {
            applyToThePitch(onPitch, event);
            history.add(Set.copyOf(onPitch));
        }
        return history;
    }

    private Set<FieldPlayer> startersOf(PreparedMatch match) {
        Set<FieldPlayer> starters = new HashSet<>();
        starters.addAll(startersOf(match.home(), MatchSide.HOME));
        starters.addAll(startersOf(match.away(), MatchSide.AWAY));
        return starters;
    }

    private List<FieldPlayer> startersOf(Team team, MatchSide side) {
        return team.starters().stream()
                .map(player -> new FieldPlayer(player, side))
                .toList();
    }

    private void applyToThePitch(Set<FieldPlayer> onPitch, MatchEvent event) {
        switch (event.type()) {
            case SUBSTITUTION -> {
                onPitch.remove(primaryOf(event));
                onPitch.add(secondaryOf(event));
            }
            case INJURY, RED_CARD, SECOND_YELLOW_CARD -> onPitch.remove(primaryOf(event));
            default -> {
            }
        }
    }

    private FieldPlayer primaryOf(MatchEvent event) {
        Participants participants = event.participants();
        Player player = participants.primary().orElseThrow();
        MatchSide side = participants.primarySide().orElseThrow();
        return new FieldPlayer(player, side);
    }

    private FieldPlayer secondaryOf(MatchEvent event) {
        Participants participants = event.participants();
        Player player = participants.secondary().orElseThrow();
        MatchSide side = participants.secondarySide().orElseThrow();
        return new FieldPlayer(player, side);
    }

    private FieldPlayer receiverOf(MatchEvent pass) {
        EventDetail.Pass detail = (EventDetail.Pass) pass.detail();
        return new FieldPlayer(detail.receiver(), detail.receiverSide());
    }

    private Set<FieldPlayer> playersOf(PitchScene scene) {
        Set<FieldPlayer> players = new HashSet<>();
        for (PlayerSpot spot : scene.players()) {
            players.add(spot.player());
        }
        return players;
    }

    private long countOfSide(Set<FieldPlayer> players, MatchSide side) {
        return players.stream()
                .filter(player -> player.side() == side)
                .count();
    }

    private record RealMatch(PreparedMatch match, List<MatchEvent> events, List<PitchScene> scenes) {

        PitchScene sceneAfter(MatchEvent event) {
            int index = events.indexOf(event);
            return scenes.get(index + 1);
        }
    }
}
