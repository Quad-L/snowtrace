package io.github.quadl.snowtrace.condition;

/** 優先順位と条件の組を持つもの。会話や時間帯が実装する。 */
public interface Prioritized {

	/** 優先順位。大きいほど先に選ばれる。 */
	int priority();

	ConditionSet conditionSet();

}
