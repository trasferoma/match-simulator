package org.tasktelemetry.matchsimulator.dugout;

import java.util.function.ToIntFunction;

import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public enum Skill {
    PASSING(PlayerAttributes::passing),
    DRIBBLING(PlayerAttributes::dribbling),
    SHOOTING(PlayerAttributes::shooting),
    TACKLING(PlayerAttributes::tackling),
    POSITIONING(PlayerAttributes::positioning),
    PACE(PlayerAttributes::pace),
    AERIAL(PlayerAttributes::aerial),
    GOALKEEPING(PlayerAttributes::goalkeeping),
    STAMINA(PlayerAttributes::stamina);

    private final ToIntFunction<PlayerAttributes> reading;

    Skill(ToIntFunction<PlayerAttributes> reading) {
        this.reading = reading;
    }

    public int valueIn(PlayerAttributes attributes) {
        return reading.applyAsInt(attributes);
    }
}
