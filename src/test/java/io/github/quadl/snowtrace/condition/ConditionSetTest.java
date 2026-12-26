package io.github.quadl.snowtrace.condition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConditionSetTest {

	private static final ConditionSet FLAG_A_AND_LOOP_2 = new ConditionSet(
			List.of(new Condition.FlagOn("a"), new Condition.LoopIs(2)));

	@Test
	@DisplayName("1: ALWAYS（条件 0 個）は、いつでも成り立つ")
	void alwaysIsSatisfied() {
		PlayerSnapshot player = new PlayerSnapshot(Gender.MALE, 1, Set.of());

		assertThat(ConditionSet.ALWAYS.isSatisfiedBy(player)).isTrue();
	}

	@Test
	@DisplayName("2: 条件 2 つを両方満たすと成り立つ")
	void isSatisfiedWhenAllConditionsHold() {
		PlayerSnapshot player = new PlayerSnapshot(Gender.MALE, 2, Set.of("a"));

		assertThat(FLAG_A_AND_LOOP_2.isSatisfiedBy(player)).isTrue();
	}

	@Test
	@DisplayName("3: 条件 2 つのうち 1 つだけでは成り立たない")
	void isNotSatisfiedWhenOnlyOneConditionHolds() {
		PlayerSnapshot onlyFlag = new PlayerSnapshot(Gender.MALE, 1, Set.of("a"));
		PlayerSnapshot onlyLoop = new PlayerSnapshot(Gender.MALE, 2, Set.of());

		assertThat(FLAG_A_AND_LOOP_2.isSatisfiedBy(onlyFlag)).isFalse();
		assertThat(FLAG_A_AND_LOOP_2.isSatisfiedBy(onlyLoop)).isFalse();
	}

}
