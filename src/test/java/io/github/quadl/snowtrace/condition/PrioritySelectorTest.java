package io.github.quadl.snowtrace.condition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PrioritySelectorTest {

	/** テスト用の候補。本物の会話や時間帯はモジュール 3 で作る。 */
	private record Candidate(String text, int priority, ConditionSet conditionSet) implements Prioritized {
	}

	private static final PlayerSnapshot FIRST_LOOP = new PlayerSnapshot(Gender.MALE, 1, Set.of());

	private static final Candidate LOW = new Candidate("low", 10, ConditionSet.ALWAYS);
	private static final Candidate MIDDLE = new Candidate("middle", 20, ConditionSet.ALWAYS);
	private static final Candidate HIGH_ONLY_LOOP_2 = new Candidate("high", 30, only(new Condition.LoopIs(2)));

	private static ConditionSet only(Condition condition) {
		return new ConditionSet(List.of(condition));
	}

	@Test
	@DisplayName("1: 成り立つものが複数あれば、優先順位が一番高いものを選ぶ")
	void selectsHighestPriority() {
		assertThat(PrioritySelector.select(List.of(LOW, MIDDLE), FIRST_LOOP)).contains(MIDDLE);
	}

	@Test
	@DisplayName("2: 一番高いものが成り立たなければ、成り立つ中で一番高いものを選ぶ")
	void skipsUnsatisfiedCandidate() {
		assertThat(PrioritySelector.select(List.of(LOW, MIDDLE, HIGH_ONLY_LOOP_2), FIRST_LOOP)).contains(MIDDLE);
	}

	@Test
	@DisplayName("3: 1 つも成り立たなければ空")
	void returnsEmptyWhenNothingIsSatisfied() {
		assertThat(PrioritySelector.select(List.of(HIGH_ONLY_LOOP_2), FIRST_LOOP)).isEmpty();
	}

	@Test
	@DisplayName("4: 候補が 0 個なら空")
	void returnsEmptyWhenThereAreNoCandidates() {
		assertThat(PrioritySelector.select(List.<Candidate>of(), FIRST_LOOP)).isEmpty();
	}

	@Test
	@DisplayName("5: 候補の並び順を逆にしても、同じものを選ぶ")
	void doesNotDependOnOrder() {
		List<Candidate> candidates = List.of(LOW, MIDDLE, HIGH_ONLY_LOOP_2);

		assertThat(PrioritySelector.select(candidates, FIRST_LOOP)).contains(MIDDLE);
		assertThat(PrioritySelector.select(candidates.reversed(), FIRST_LOOP)).contains(MIDDLE);
	}

	@Test
	@DisplayName("6: 同じ優先順位が 2 つあれば、今は成り立たない候補どうしでも例外")
	void rejectsDuplicatePriority() {
		Candidate duplicate = new Candidate("duplicate", 30, only(new Condition.FlagOn("a")));

		assertThatIllegalArgumentException()
				.isThrownBy(() -> PrioritySelector.select(List.of(LOW, HIGH_ONLY_LOOP_2, duplicate), FIRST_LOOP));
	}

	@Test
	@DisplayName("7: 基本設計 2.3 の写真屋の主人の例")
	void photoShopOwnerExample() {
		List<Candidate> dialogues = List.of(
				new Candidate("まだ取りに来ないんだよ", 30, only(new Condition.LoopIs(2))),
				new Candidate("取りに来ないままでね", 20, only(new Condition.FlagOn("heard_photo_shop"))),
				new Candidate("いらっしゃい", 10, ConditionSet.ALWAYS));
		PlayerSnapshot heard = new PlayerSnapshot(Gender.MALE, 1, Set.of("heard_photo_shop"));
		PlayerSnapshot secondLoop = new PlayerSnapshot(Gender.MALE, 2, Set.of("heard_photo_shop"));

		assertThat(PrioritySelector.select(dialogues, FIRST_LOOP)).map(Candidate::text).contains("いらっしゃい");
		assertThat(PrioritySelector.select(dialogues, heard)).map(Candidate::text).contains("取りに来ないままでね");
		assertThat(PrioritySelector.select(dialogues, secondLoop)).map(Candidate::text).contains("まだ取りに来ないんだよ");
	}

}
