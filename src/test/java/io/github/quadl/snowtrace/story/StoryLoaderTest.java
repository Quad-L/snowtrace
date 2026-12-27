package io.github.quadl.snowtrace.story;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import io.github.quadl.snowtrace.TestcontainersConfiguration;
import io.github.quadl.snowtrace.condition.Condition;
import io.github.quadl.snowtrace.condition.ConditionSet;
import io.github.quadl.snowtrace.condition.Gender;
import io.github.quadl.snowtrace.condition.PlayerSnapshot;
import io.github.quadl.snowtrace.condition.PrioritySelector;

/** 物語のデータ（R__story_data.sql）を DB から正しく読み込めるかを確かめる（詳細設計 3.6）。 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class StoryLoaderTest {

	/** No. 1: Spring が起動時に作ったもの。受け取れなければ、このクラスのテストはすべて失敗する。 */
	@Autowired
	Story story;

	@Autowired
	StoryLoader loader;

	@Autowired
	JdbcClient jdbc;

	@Test
	@DisplayName("2: 場所")
	void loadsLocation() {
		assertThat(story.location("home")).contains(new Location("home", "主人公の家", "home.json", false));
	}

	@Test
	@DisplayName("3: 高校にいる人・物")
	void loadsTargetsAtSchool() {
		assertThat(story.targetsAt("school")).extracting(Target::key)
				.containsExactlyInAnyOrder("best_friend", "homeroom_teacher", "k_seat");
	}

	@Test
	@DisplayName("4: 担任の現れる条件、歩く道、呼び方")
	void loadsHomeroomTeacher() {
		assertThat(story.target("homeroom_teacher")).contains(new Target("homeroom_teacher", "school",
				TargetKind.PERSON, "担任", "homeroom_teacher", new Position(5, 1),
				only(new Condition.FlagOn("talked_to_friend")),
				List.of(new Position(4, 1), new Position(5, 1), new Position(6, 1), new Position(5, 1)),
				Map.of(Gender.MALE, "くん", Gender.FEMALE, "さん")));
	}

	@Test
	@DisplayName("5: 黒電話の最初の会話は、セリフが順番どおりで、結果はフラグを立てる")
	void loadsFirstPhoneDialogue() {
		Dialogue dialogue = dialogue("black_phone", "black_phone_first");

		assertThat(dialogue.lines()).containsExactly(
				new DialogueLine(null, "K の家にかけてみる"),
				new DialogueLine(null, "呼び出し音が鳴り続けている……"),
				new DialogueLine(null, "K を探そう"));
		assertThat(dialogue.effects()).containsExactly(new DialogueEffect.SetFlag("decided_to_search"));
	}

	@Test
	@DisplayName("6: 条件の指定がない会話は ALWAYS")
	void missingConditionBecomesAlways() {
		assertThat(dialogue("mother", "mother_default").conditionSet()).isEqualTo(ConditionSet.ALWAYS);
	}

	@Test
	@DisplayName("7: 家の出入口")
	void loadsExit() {
		assertThat(story.exitsAt("home")).containsExactly(new LocationExit("home_to_school", "home",
				new Position(4, 7), "school", new Position(1, 6), only(new Condition.FlagOn("decided_to_search")),
				"まだ出かける気になれない"));
	}

	@Test
	@DisplayName("8: 手がかりの一覧")
	void loadsMemos() {
		assertThat(story.memos(Set.of("decided_to_search", "talked_to_friend", "heard_photo_shop")))
				.containsExactly("K を探そう。まずは高校へ", "K は写真屋に何か預けていたらしい");
		assertThat(story.memos(Set.of())).isEmpty();
	}

	@Test
	@DisplayName("9: K の席の会話は、主人公の性別で変わる")
	void selectsSeatDialogueByGender() {
		assertThat(selectedDialogue("k_seat", new PlayerSnapshot(Gender.MALE, 1, Set.of())).lines().getFirst().body())
				.startsWith("北見 かれんの席だ");
		assertThat(selectedDialogue("k_seat", new PlayerSnapshot(Gender.FEMALE, 1, Set.of())).lines().getFirst().body())
				.startsWith("北川 恒一の席だ");
	}

	@Test
	@DisplayName("10: 黒電話はフラグで、母は周回で会話が変わる")
	void selectsDialogueByFlagAndLoop() {
		PlayerSnapshot start = new PlayerSnapshot(Gender.MALE, 1, Set.of());
		PlayerSnapshot called = new PlayerSnapshot(Gender.MALE, 1, Set.of("decided_to_search"));
		PlayerSnapshot secondLoop = new PlayerSnapshot(Gender.MALE, 2, Set.of());

		assertThat(selectedDialogue("black_phone", start).key()).isEqualTo("black_phone_first");
		assertThat(selectedDialogue("black_phone", called).key()).isEqualTo("black_phone_again");
		assertThat(selectedDialogue("mother", start).key()).isEqualTo("mother_default");
		assertThat(selectedDialogue("mother", secondLoop).key()).isEqualTo("mother_loop2");
	}

	@Test
	@DisplayName("11: 時間帯はフラグで変わる")
	void selectsTimePhase() {
		assertThat(PrioritySelector.select(story.timePhases(), new PlayerSnapshot(Gender.MALE, 1, Set.of())))
				.map(TimePhase::phase).contains(Phase.MORNING);
		assertThat(PrioritySelector.select(story.timePhases(),
				new PlayerSnapshot(Gender.MALE, 1, Set.of("heard_photo_shop"))))
				.map(TimePhase::phase).contains(Phase.NOON);
	}

	@Test
	@Transactional // 入れた行はテストのあとで取り消される
	@DisplayName("12: 今の物語のデータにない ending と、条件が 0 個の組も読める")
	void loadsEndingAndEmptyConditionSet() {
		jdbc.sql("insert into condition_set (condition_set_id, note) values (9001, '条件が 0 個')").update();
		jdbc.sql("""
				insert into dialogue (dialogue_key, target_key, priority, condition_set_id)
				values ('test_ending', 'mother', 99, 9001)
				""").update();
		jdbc.sql("""
				insert into dialogue_effect (dialogue_key, seq, kind, value)
				values ('test_ending', 1, 'ending', null)
				""").update();

		Dialogue dialogue = loader.load().dialoguesOf("mother").stream()
				.filter(candidate -> candidate.key().equals("test_ending")).findFirst().orElseThrow();

		assertThat(dialogue.effects()).containsExactly(new DialogueEffect.Ending());
		assertThat(dialogue.conditionSet()).isEqualTo(ConditionSet.ALWAYS);
	}

	@Test
	@Transactional
	@DisplayName("13: DB に入れた順ではなく、seq の順に並べる")
	void sortsBySeq() {
		jdbc.sql("""
				insert into dialogue (dialogue_key, target_key, priority, condition_set_id)
				values ('test_order', 'mother', 99, null)
				""").update();
		jdbc.sql("""
				insert into dialogue_line (dialogue_key, seq, speaker, body)
				values ('test_order', 2, null, 'あと'), ('test_order', 1, null, '先')
				""").update();
		jdbc.sql("""
				insert into dialogue_effect (dialogue_key, seq, kind, value)
				values ('test_order', 2, 'ending', null), ('test_order', 1, 'set_flag', 'talked_to_friend')
				""").update();
		jdbc.sql("""
				insert into target_route (target_key, seq, x, y) values ('mother', 2, 2, 2), ('mother', 1, 1, 1)
				""").update();

		Story reloaded = loader.load();

		Dialogue dialogue = reloaded.dialoguesOf("mother").stream()
				.filter(candidate -> candidate.key().equals("test_order")).findFirst().orElseThrow();
		assertThat(dialogue.lines()).extracting(DialogueLine::body).containsExactly("先", "あと");
		assertThat(dialogue.effects()).containsExactly(new DialogueEffect.SetFlag("talked_to_friend"),
				new DialogueEffect.Ending());
		assertThat(reloaded.target("mother").orElseThrow().route())
				.containsExactly(new Position(1, 1), new Position(2, 2));
	}

	private Dialogue dialogue(String targetKey, String dialogueKey) {
		return story.dialoguesOf(targetKey).stream()
				.filter(candidate -> candidate.key().equals(dialogueKey)).findFirst().orElseThrow();
	}

	private Dialogue selectedDialogue(String targetKey, PlayerSnapshot player) {
		return PrioritySelector.select(story.dialoguesOf(targetKey), player).orElseThrow();
	}

	private static ConditionSet only(Condition condition) {
		return new ConditionSet(List.of(condition));
	}

}
