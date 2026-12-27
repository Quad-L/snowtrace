package io.github.quadl.snowtrace.story;

import io.github.quadl.snowtrace.condition.ConditionSet;
import io.github.quadl.snowtrace.condition.Prioritized;

/** 時間帯と、その時間帯になる条件。 */
public record TimePhase(Phase phase, int priority, ConditionSet conditionSet) implements Prioritized {
}
