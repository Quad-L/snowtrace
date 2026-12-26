package io.github.quadl.snowtrace.condition;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 条件の組が成り立つもののうち、優先順位が一番高いものを選ぶ。 */
public final class PrioritySelector {

	private PrioritySelector() {
	}

	/** 1 つも成り立たなければ空を返す。候補の中に同じ優先順位があれば例外を投げる。 */
	public static <T extends Prioritized> Optional<T> select(List<T> candidates, PlayerSnapshot player) {
		requireUniquePriorities(candidates);
		return candidates.stream()
				.filter(candidate -> candidate.conditionSet().isSatisfiedBy(player))
				.max(Comparator.comparingInt(Prioritized::priority));
	}

	private static void requireUniquePriorities(List<? extends Prioritized> candidates) {
		Set<Integer> seen = new HashSet<>();
		for (Prioritized candidate : candidates) {
			if (!seen.add(candidate.priority())) {
				throw new IllegalArgumentException("同じ優先順位が 2 つ以上あります: " + candidate.priority());
			}
		}
	}

}
