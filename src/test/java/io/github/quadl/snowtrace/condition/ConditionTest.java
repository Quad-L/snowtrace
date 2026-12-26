package io.github.quadl.snowtrace.condition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConditionTest {

	private static final PlayerSnapshot WITH_FLAG_A = new PlayerSnapshot(Gender.MALE, 1, Set.of("a"));
	private static final PlayerSnapshot WITHOUT_FLAG = new PlayerSnapshot(Gender.MALE, 1, Set.of());

	@Test
	@DisplayName("1: FlagOn は、フラグが立っているときだけ成り立つ")
	void flagOn() {
		Condition condition = new Condition.FlagOn("a");

		assertThat(condition.test(WITH_FLAG_A)).isTrue();
		assertThat(condition.test(WITHOUT_FLAG)).isFalse();
	}

	@Test
	@DisplayName("2: FlagOff は、フラグが立っていないときだけ成り立つ")
	void flagOff() {
		Condition condition = new Condition.FlagOff("a");

		assertThat(condition.test(WITH_FLAG_A)).isFalse();
		assertThat(condition.test(WITHOUT_FLAG)).isTrue();
	}

	@Test
	@DisplayName("3: GenderIs は、性別が一致するときだけ成り立つ")
	void genderIs() {
		Condition condition = new Condition.GenderIs(Gender.MALE);

		assertThat(condition.test(new PlayerSnapshot(Gender.MALE, 1, Set.of()))).isTrue();
		assertThat(condition.test(new PlayerSnapshot(Gender.FEMALE, 1, Set.of()))).isFalse();
	}

	@Test
	@DisplayName("4: LoopIs は、何周目かが一致するときだけ成り立つ")
	void loopIs() {
		Condition condition = new Condition.LoopIs(2);

		assertThat(condition.test(new PlayerSnapshot(Gender.MALE, 2, Set.of()))).isTrue();
		assertThat(condition.test(new PlayerSnapshot(Gender.MALE, 1, Set.of()))).isFalse();
		assertThat(condition.test(new PlayerSnapshot(Gender.MALE, 3, Set.of()))).isFalse();
	}

	@Test
	@DisplayName("5: fromDb は、4 種類をそれぞれ正しい record にする")
	void fromDbCreatesEachKind() {
		assertThat(Condition.fromDb("flag_on", "a")).isEqualTo(new Condition.FlagOn("a"));
		assertThat(Condition.fromDb("flag_off", "a")).isEqualTo(new Condition.FlagOff("a"));
		assertThat(Condition.fromDb("gender", "male")).isEqualTo(new Condition.GenderIs(Gender.MALE));
		assertThat(Condition.fromDb("gender", "female")).isEqualTo(new Condition.GenderIs(Gender.FEMALE));
		assertThat(Condition.fromDb("loop", "2")).isEqualTo(new Condition.LoopIs(2));
	}

	@Test
	@DisplayName("6: fromDb は、知らない種類なら例外")
	void fromDbRejectsUnknownKind() {
		assertThatIllegalArgumentException().isThrownBy(() -> Condition.fromDb("flag_onn", "a"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "flag_on", "flag_off" })
	@DisplayName("7: fromDb は、フラグの名前が空なら例外")
	void fromDbRejectsEmptyFlagKey(String kind) {
		assertThatIllegalArgumentException().isThrownBy(() -> Condition.fromDb(kind, ""));
	}

	@Test
	@DisplayName("8: fromDb は、知らない性別なら例外")
	void fromDbRejectsUnknownGender() {
		assertThatIllegalArgumentException().isThrownBy(() -> Condition.fromDb("gender", "man"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "two", "0" })
	@DisplayName("9: fromDb は、周回が数字でないか 1 より小さければ例外")
	void fromDbRejectsInvalidLoop(String value) {
		assertThatIllegalArgumentException().isThrownBy(() -> Condition.fromDb("loop", value));
	}

}
