package org.tasktelemetry.matchsimulator.league.leaders;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;

record TalliedPlayer(PlayerId id, PlayerKey player, SeasonTally tally) {
}
