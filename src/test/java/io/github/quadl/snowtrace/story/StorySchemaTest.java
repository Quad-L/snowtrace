package io.github.quadl.snowtrace.story;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import io.github.quadl.snowtrace.TestcontainersConfiguration;

/**
 * 物語の表の制約が働くかを確かめる（詳細設計 2.6）。
 * 物語のデータに頼らないよう、テスト用の場所と人を自分で入れてから確かめる。
 * テストごとに変更は取り消される（@Transactional）。
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class StorySchemaTest {

	@Autowired
	JdbcClient jdbc;

	@BeforeEach
	void insertTestTarget() {
		jdbc.sql("""
				insert into location (location_key, name, map_file, outdoor)
				values ('test_place', 'テストの場所', 'test.json', false)
				""").update();
		jdbc.sql("""
				insert into target (target_key, location_key, kind, name, sprite, x, y, condition_set_id)
				values ('test_person', 'test_place', 'person', 'テストの人', null, 1, 1, null)
				""").update();
		jdbc.sql("""
				insert into dialogue (dialogue_key, target_key, priority, condition_set_id)
				values ('test_dialogue', 'test_person', 10, null)
				""").update();
	}

	@Test
	@DisplayName("1: DB の版は 18")
	void databaseIsPostgres18() {
		String version = jdbc.sql("show server_version").query(String.class).single();

		assertThat(version).startsWith("18.");
	}

	@Test
	@DisplayName("2: 14 個の表がそろっている")
	void allTablesExist() {
		List<String> tables = jdbc.sql("""
				select table_name from information_schema.tables
				where table_schema = 'public' and table_type = 'BASE TABLE'
				  and table_name <> 'flyway_schema_history'
				""").query(String.class).list();

		assertThat(tables).containsExactlyInAnyOrder(
				"location", "target", "target_route", "call_name", "dialogue", "dialogue_line",
				"dialogue_effect", "location_exit", "flag", "time_phase", "condition_set", "condition_item",
				"player", "player_flag");
	}

	@Test
	@DisplayName("3: 同じ相手に、同じ優先順位の会話は入れられない")
	void duplicatePriorityIsRejected() {
		assertThatThrownBy(() -> jdbc.sql("""
				insert into dialogue (dialogue_key, target_key, priority, condition_set_id)
				values ('test_dialogue_2', 'test_person', 10, null)
				""").update()).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("4: 人・物の種類に animal は入れられない")
	void unknownTargetKindIsRejected() {
		assertThatThrownBy(() -> jdbc.sql("""
				insert into target (target_key, location_key, kind, name, sprite, x, y, condition_set_id)
				values ('test_cat', 'test_place', 'animal', '猫', null, 2, 2, null)
				""").update()).isInstanceOf(DataIntegrityViolationException.class);
	}

	@ParameterizedTest(name = "5: 条件 {0} = {1} は入れられない")
	@CsvSource({ "gender, man", "loop, 0", "loop, two" })
	void invalidConditionValueIsRejected(String kind, String value) {
		jdbc.sql("insert into condition_set (condition_set_id, note) values (9001, 'テスト')").update();

		assertThatThrownBy(() -> jdbc.sql("""
				insert into condition_item (condition_set_id, seq, kind, value)
				values (9001, 1, :kind, :value)
				""").param("kind", kind).param("value", value).update())
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("6a: 値のない set_flag は入れられない")
	void setFlagWithoutValueIsRejected() {
		assertThatThrownBy(() -> insertEffect("set_flag", null))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("6b: 値のある ending は入れられない")
	void endingWithValueIsRejected() {
		insertTestFlag();

		assertThatThrownBy(() -> insertEffect("ending", "test_flag"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("7: flag にないフラグを立てる set_flag は入れられない")
	void setFlagOfUnknownFlagIsRejected() {
		assertThatThrownBy(() -> insertEffect("set_flag", "no_such_flag"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("8: メモがあって順番がないフラグは入れられない")
	void memoWithoutOrderIsRejected() {
		assertThatThrownBy(() -> jdbc.sql("""
				insert into flag (flag_key, description, memo, memo_order)
				values ('test_memo_flag', 'テスト', 'メモの文', null)
				""").update()).isInstanceOf(DataIntegrityViolationException.class);
	}

	private void insertTestFlag() {
		jdbc.sql("""
				insert into flag (flag_key, description, memo, memo_order)
				values ('test_flag', 'テスト', null, null)
				""").update();
	}

	private void insertEffect(String kind, String value) {
		jdbc.sql("""
				insert into dialogue_effect (dialogue_key, seq, kind, value)
				values ('test_dialogue', 1, :kind, :value)
				""").param("kind", kind).param("value", value).update();
	}

}
