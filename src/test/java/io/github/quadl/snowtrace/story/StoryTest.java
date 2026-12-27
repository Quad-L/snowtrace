package io.github.quadl.snowtrace.story;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.quadl.snowtrace.condition.ConditionSet;

/** DB を使わず、手で作った record で Story の探し方を確かめる（詳細設計 3.6）。 */
class StoryTest {

	private static final Position ORIGIN = new Position(0, 0);
	private static final Location HOME = new Location("home", "家", "home.json", false);
	private static final Target MOTHER = new Target("mother", "home", TargetKind.PERSON, "母", "mother", ORIGIN,
			ConditionSet.ALWAYS, List.of(), Map.of());
	private static final Dialogue GREETING = new Dialogue("greeting", "mother", 10, ConditionSet.ALWAYS,
			List.of(new DialogueLine("母", "おはよう")), List.of());
	private static final LocationExit DOOR = new LocationExit("door", "home", ORIGIN, "home", ORIGIN,
			ConditionSet.ALWAYS, null);
	private static final Flag SECOND_MEMO = new Flag("second", "2 番目", "メモ 2", 2);
	private static final Flag FIRST_MEMO = new Flag("first", "1 番目", "メモ 1", 1);
	private static final Flag NO_MEMO = new Flag("no_memo", "メモなし", null, null);
	private static final TimePhase MORNING = new TimePhase(Phase.MORNING, 10, ConditionSet.ALWAYS);

	private static final Story STORY = new Story(List.of(HOME), List.of(MOTHER), List.of(GREETING), List.of(DOOR),
			List.of(SECOND_MEMO, FIRST_MEMO, NO_MEMO), List.of(MORNING));

	@Test
	@DisplayName("1: キーで探せる。ないキーなら空の Optional")
	void findsByKey() {
		assertThat(STORY.location("home")).contains(HOME);
		assertThat(STORY.target("mother")).contains(MOTHER);
		assertThat(STORY.exit("door")).contains(DOOR);
		assertThat(STORY.hasFlag("no_memo")).isTrue();

		assertThat(STORY.location("nowhere")).isEmpty();
		assertThat(STORY.target("nobody")).isEmpty();
		assertThat(STORY.exit("no_exit")).isEmpty();
		assertThat(STORY.hasFlag("no_flag")).isFalse();
	}

	@Test
	@DisplayName("2: 場所・相手ごとの一覧。ないキーなら空のリスト")
	void listsByOwner() {
		assertThat(STORY.targetsAt("home")).containsExactly(MOTHER);
		assertThat(STORY.exitsAt("home")).containsExactly(DOOR);
		assertThat(STORY.dialoguesOf("mother")).containsExactly(GREETING);

		assertThat(STORY.targetsAt("nowhere")).isNotNull().isEmpty();
		assertThat(STORY.exitsAt("nowhere")).isNotNull().isEmpty();
		assertThat(STORY.dialoguesOf("nobody")).isNotNull().isEmpty();
	}

	@Test
	@DisplayName("3: memos は、渡したフラグのうちメモのあるものを、順番どおりに返す")
	void memosAreOrdered() {
		assertThat(STORY.memos(Set.of("second", "first", "no_memo"))).containsExactly("メモ 1", "メモ 2");
		assertThat(STORY.memos(Set.of("second"))).containsExactly("メモ 2");
	}

	@Test
	@DisplayName("3b: メモが多くても順番どおり（2 つだけだと、並べ忘れても偶然通ることがある）")
	void manyMemosAreOrdered() {
		List<Flag> flags = Stream.of(4, 1, 6, 3, 5, 2)
				.map(order -> new Flag("flag" + order, "テスト", "メモ " + order, order)).toList();
		Story story = new Story(List.of(), List.of(), List.of(), List.of(), flags, List.of());

		assertThat(story.memos(Set.of("flag1", "flag2", "flag3", "flag4", "flag5", "flag6")))
				.containsExactly("メモ 1", "メモ 2", "メモ 3", "メモ 4", "メモ 5", "メモ 6");
	}

	@Test
	@DisplayName("4: 同じキーが 2 つあれば例外")
	void rejectsDuplicateKey() {
		assertThatIllegalArgumentException()
				.isThrownBy(() -> new Story(List.of(HOME, HOME), List.of(), List.of(), List.of(), List.of(), List.of()))
				.withMessageContaining("home");
	}

	@Test
	@DisplayName("5: 作ったあとで渡したリストを書き換えても、中身は変わらない")
	void isNotAffectedByLaterChanges() {
		List<Position> route = new ArrayList<>(List.of(ORIGIN));
		Target walker = new Target("walker", "home", TargetKind.PERSON, "歩く人", null, ORIGIN, ConditionSet.ALWAYS,
				route, Map.of());
		List<Target> targets = new ArrayList<>(List.of(walker));
		List<TimePhase> timePhases = new ArrayList<>(List.of(MORNING));
		Story story = new Story(List.of(HOME), targets, List.of(), List.of(), List.of(), timePhases);

		route.clear();
		targets.clear();
		timePhases.clear();

		assertThat(story.targetsAt("home")).containsExactly(walker);
		assertThat(walker.route()).containsExactly(ORIGIN);
		assertThat(story.timePhases()).containsExactly(MORNING);
	}

}
