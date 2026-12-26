package io.github.quadl.snowtrace.condition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlayerSnapshotTest {

	@Test
	@DisplayName("1: 渡した Set をあとで書き換えても、hasFlag の結果が変わらない")
	void isNotAffectedByLaterChangesToOriginalSet() {
		Set<String> flags = new HashSet<>(Set.of("a"));
		PlayerSnapshot player = new PlayerSnapshot(Gender.MALE, 1, flags);

		flags.remove("a");
		flags.add("b");

		assertThat(player.hasFlag("a")).isTrue();
		assertThat(player.hasFlag("b")).isFalse();
	}

	@Test
	@DisplayName("2: currentLoop が 0 なら例外")
	void rejectsLoopLessThanOne() {
		assertThatIllegalArgumentException()
				.isThrownBy(() -> new PlayerSnapshot(Gender.MALE, 0, Set.of()));
	}

	@Test
	@DisplayName("3: gender が null なら例外")
	void rejectsNullGender() {
		assertThatNullPointerException()
				.isThrownBy(() -> new PlayerSnapshot(null, 1, Set.of()));
	}

}
