package org.tasktelemetry.matchsimulator.narration;

import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class PitchDrawing {

    static final String INDENT = "    ";
    private static final String WORD_SEPARATOR = " ";
    private static final String SCORE_FORMAT = " (%d - %d)";
    private static final char FIELD_END = '|';
    private static final char ZONE = '_';
    private static final char BALL_MOVING_RIGHT = '>';
    private static final char BALL_MOVING_LEFT = '<';
    private static final char BALL_STOPPED = 'O';
    private static final int LAST_COLUMN = PitchView.COLUMN_COUNT - 1;

    private final SetupDescription setupDescription;

    public PitchDrawing(UserMessages messages) {
        this.setupDescription = new SetupDescription(messages);
    }

    public String draw(MatchEvent event, TeamNames teamNames, Score score, MatchSetups setups) {
        PitchView view = view(event, score, setups);
        return draw(view, teamNames);
    }

    public String draw(PitchView view, TeamNames teamNames) {
        char ballCharacter = ballCharacterOf(view.ball());
        String field = renderField(view.column(), ballCharacter);
        String scoreText = SCORE_FORMAT.formatted(view.score().home(), view.score().away());
        String homeSetup = setupDescription.of(view.setups().home());
        String awaySetup = setupDescription.of(view.setups().away());
        String home = teamNames.home() + WORD_SEPARATOR + homeSetup;
        String away = awaySetup + WORD_SEPARATOR + teamNames.away();
        return INDENT + home + WORD_SEPARATOR + field + WORD_SEPARATOR + away + scoreText;
    }

    public PitchView view(MatchEvent positionEvent, MatchEvent scoreEvent, NarrationContext context) {
        Score score = context.scoreAfter(scoreEvent);
        MatchSetups setups = context.setupsAfter(scoreEvent);
        PitchView view = view(positionEvent, score, setups);
        Optional<Score> shootoutScore = context.shootoutScoreAtTheEndOf(positionEvent);
        return shootoutScore.map(view::withShootoutScore).orElse(view);
    }

    public PitchView view(MatchEvent event, Score score, MatchSetups setups) {
        BallDepiction depiction = BallDepiction.of(event.type());
        int ballColumn = columnOf(event.ball());
        BallMark ballMark = ballMarkOf(event, depiction);
        PitchView view = new PitchView(ballColumn, ballMark, score, setups, event.time());
        return withShootoutScoreOf(event, view);
    }

    private PitchView withShootoutScoreOf(MatchEvent event, PitchView view) {
        if (event.detail() instanceof EventDetail.ShootoutKick kick) {
            Score kickScore = new Score(kick.homeScore(), kick.awayScore());
            return view.withShootoutScore(kickScore);
        }
        if (event.type() == EventType.SHOOTOUT_START) {
            return view.withShootoutScore(Score.goalless());
        }
        return view;
    }

    private String renderField(int ballColumn, char ballCharacter) {
        StringBuilder field = new StringBuilder();
        field.append(FIELD_END);
        for (int column = 0; column < PitchView.COLUMN_COUNT; column++) {
            char character = column == ballColumn ? ballCharacter : ZONE;
            field.append(character);
        }
        field.append(FIELD_END);
        return field.toString();
    }

    private BallMark ballMarkOf(MatchEvent event, BallDepiction depiction) {
        return switch (depiction) {
            case IN_PLAY -> movingBallOf(event.ball().possession());
            case STOPPED_IN_EVENT_ZONE -> BallMark.STOPPED;
        };
    }

    private char ballCharacterOf(BallMark ballMark) {
        return switch (ballMark) {
            case MOVING_RIGHT -> BALL_MOVING_RIGHT;
            case MOVING_LEFT -> BALL_MOVING_LEFT;
            case STOPPED -> BALL_STOPPED;
        };
    }

    private int columnOf(BallPosition ball) {
        int ordinal = ball.zoneRole().ordinal();
        return switch (ball.possession()) {
            case HOME -> ordinal;
            case AWAY -> LAST_COLUMN - ordinal;
        };
    }

    private BallMark movingBallOf(MatchSide possession) {
        return switch (possession) {
            case HOME -> BallMark.MOVING_RIGHT;
            case AWAY -> BallMark.MOVING_LEFT;
        };
    }
}
