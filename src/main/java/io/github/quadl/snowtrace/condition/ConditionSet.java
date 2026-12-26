package io.github.quadl.snowtrace.condition;

import java.util.List;

/** 条件の組。すべての条件を満たすと成り立つ。 */
public record ConditionSet(List<Condition> conditions) {

	/** 条件が 0 個の組。いつでも成り立つ。 */
	public static final ConditionSet ALWAYS = new ConditionSet(List.of());

	public ConditionSet {
		conditions = List.copyOf(conditions);
	}

	public boolean isSatisfiedBy(PlayerSnapshot player) {
		// allMatch は、条件が 0 個なら true を返す
		return conditions.stream().allMatch(condition -> condition.test(player));
	}

}
