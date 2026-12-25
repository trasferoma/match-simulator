package org.tasktelemetry.matchsimulator.calibration.agents;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Function;

import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.agents.AgentMatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;

public enum EngineChoice {
    CURRENT("current", "attuale", MatchEngine::new),
    AGENTS("agents", "nuovo", EngineChoice::agentEngine);

    private final String option;
    private final String label;
    private final Function<EngineConfig, SimulationEngine> factory;

    EngineChoice(String option, String label, Function<EngineConfig, SimulationEngine> factory) {
        this.option = option;
        this.label = label;
        this.factory = factory;
    }

    public static EngineChoice fromOption(String value) {
        Objects.requireNonNull(value, "engine option must not be null");
        return Arrays.stream(values())
                .filter(choice -> choice.option.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown engine '" + value
                        + "', the engines are current and agents"));
    }

    public static AgentEngineConfig agentConfig() {
        return AgentEngineConfig.defaults();
    }

    public static SimulationEngine watchedAgents(EngineConfig rules, MotionListener listener) {
        Objects.requireNonNull(rules, "engine rules must not be null");
        Objects.requireNonNull(listener, "motion listener must not be null");
        AgentMatchEngine engine = agentEngine(rules);
        return engine.watchedBy(listener);
    }

    public SimulationEngine create(EngineConfig rules) {
        Objects.requireNonNull(rules, "engine rules must not be null");
        return factory.apply(rules);
    }

    public String label() {
        return label;
    }

    private static AgentMatchEngine agentEngine(EngineConfig rules) {
        AgentEngineConfig config = agentConfig();
        return new AgentMatchEngine(rules, config);
    }
}
