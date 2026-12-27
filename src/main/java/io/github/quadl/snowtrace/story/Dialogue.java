package io.github.quadl.snowtrace.story;

import java.util.List;

import io.github.quadl.snowtrace.condition.ConditionSet;
import io.github.quadl.snowtrace.condition.Prioritized;

/** 会話。セリフと、会話が終わったときの結果を持つ。 */
public record Dialogue(String key, String targetKey, int priority, ConditionSet conditionSet,
		List<DialogueLine> lines, List<DialogueEffect> effects) implements Prioritized {

	public Dialogue {
		lines = List.copyOf(lines);
		effects = List.copyOf(effects);
	}

}
