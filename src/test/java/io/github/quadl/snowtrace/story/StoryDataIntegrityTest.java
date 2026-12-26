package io.github.quadl.snowtrace.story;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import io.github.quadl.snowtrace.TestcontainersConfiguration;

/**
 * 物語のデータ（R__story_data.sql）の中身が、制約では表せない決まりを守っているかを確かめる（詳細設計 2.6）。
 * どれも「違反している行を探す SQL」を流し、0 件であることを確かめる。違反があれば、その行が失敗に表示される。
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class StoryDataIntegrityTest {

	/** 条件の組に条件が 1 つもなければ「条件なし」（組の指定がない場合も含む）。 */
	private static final String HAS_CONDITION = """
			exists (select 1 from condition_item ci where ci.condition_set_id = %s.condition_set_id)
			""";

	@Autowired
	JdbcClient jdbc;

	@Test
	@DisplayName("1: flag_on / flag_off の値は、すべて flag にある")
	void flagConditionsReferToExistingFlags() {
		List<String> missing = jdbc.sql("""
				select ci.condition_set_id || ':' || ci.value from condition_item ci
				where ci.kind in ('flag_on', 'flag_off')
				  and not exists (select 1 from flag f where f.flag_key = ci.value)
				""").query(String.class).list();

		assertThat(missing).as("flag にないフラグを使っている条件（組の番号:値）").isEmpty();
	}

	@Test
	@DisplayName("2: すべての人・物に、会話が 1 つ以上ある")
	void everyTargetHasDialogue() {
		List<String> silent = jdbc.sql("""
				select t.target_key from target t
				where not exists (select 1 from dialogue d where d.target_key = t.target_key)
				""").query(String.class).list();

		assertThat(silent).as("会話のない人・物").isEmpty();
	}

	@Test
	@DisplayName("3: すべての人・物で、優先順位が一番低い会話に条件がない")
	void lowestDialogueHasNoCondition() {
		List<String> violations = jdbc.sql("""
				select d.dialogue_key from dialogue d
				where d.priority = (select min(x.priority) from dialogue x where x.target_key = d.target_key)
				  and\s""" + HAS_CONDITION.formatted("d")).query(String.class).list();

		assertThat(violations).as("一番下なのに条件がある会話").isEmpty();
	}

	@Test
	@DisplayName("4: 時間帯でも、優先順位が一番低いものに条件がない")
	void lowestTimePhaseHasNoCondition() {
		List<String> violations = jdbc.sql("""
				select p.phase from time_phase p
				where p.priority = (select min(priority) from time_phase)
				  and\s""" + HAS_CONDITION.formatted("p")).query(String.class).list();

		assertThat(violations).as("一番下なのに条件がある時間帯").isEmpty();
	}

	@Test
	@DisplayName("5: 物語の表 12 個がすべて 1 行以上あり、条件の 4 種類がすべて使われている")
	void smallStoryCoversAllTablesAndConditionKinds() {
		List<String> storyTables = List.of("location", "target", "target_route", "call_name", "dialogue",
				"dialogue_line", "dialogue_effect", "location_exit", "flag", "time_phase", "condition_set",
				"condition_item");
		for (String table : storyTables) {
			// 表の名前は上の決まった一覧からだけ入れるので、SQL に直接つないでも安全
			Integer rows = jdbc.sql("select count(*) from " + table).query(Integer.class).single();
			assertThat(rows).as(table + " の行数").isPositive();
		}

		List<String> kinds = jdbc.sql("select distinct kind from condition_item").query(String.class).list();
		assertThat(kinds).containsExactlyInAnyOrder("flag_on", "flag_off", "gender", "loop");
	}

}
