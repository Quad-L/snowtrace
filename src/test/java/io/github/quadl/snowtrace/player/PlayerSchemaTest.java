package io.github.quadl.snowtrace.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.Transactional;

import io.github.quadl.snowtrace.TestcontainersConfiguration;

/**
 * プレイヤーの表の制約と、物語のデータを入れ直してもプレイヤーのデータが消えないことを確かめる（詳細設計 2.6）。
 * テストごとに変更は取り消される（@Transactional）。
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class PlayerSchemaTest {

	/** 物語の表（基本設計 2.2）。入れ直しの前後で件数を比べる。 */
	private static final List<String> STORY_TABLES = List.of("location", "target", "target_route", "call_name",
			"dialogue", "dialogue_line", "dialogue_effect", "location_exit", "flag", "time_phase", "condition_set",
			"condition_item");

	@Autowired
	JdbcClient jdbc;

	@Autowired
	DataSource dataSource;

	@Test
	@DisplayName("1a: 名前は日本語で 10 文字まで入る")
	void nameOfTenCharactersIsAccepted() {
		UUID id = insertPlayer("ゆきみがはらのはるか", "male", 1);

		String name = jdbc.sql("select name from player where player_id = :id").param("id", id)
				.query(String.class).single();
		assertThat(name).isEqualTo("ゆきみがはらのはるか");
	}

	@Test
	@DisplayName("1b: 名前が 11 文字なら入らない")
	void nameOfElevenCharactersIsRejected() {
		assertThatThrownBy(() -> insertPlayer("ゆきみがはらのはるかさ", "male", 1))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("1c: 名前が空なら入らない")
	void emptyNameIsRejected() {
		assertThatThrownBy(() -> insertPlayer("", "male", 1))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("2a: current_loop が 0 なら入らない")
	void loopZeroIsRejected() {
		assertThatThrownBy(() -> insertPlayer("ゆき", "male", 0))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("2b: gender が man なら入らない")
	void unknownGenderIsRejected() {
		assertThatThrownBy(() -> insertPlayer("ゆき", "man", 1))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	@DisplayName("3: ID を指定しなければ、UUID が自動で入る")
	void playerIdIsGenerated() {
		UUID id = insertPlayer("ゆき", "female", 1);

		assertThat(id).isNotNull();
	}

	@Test
	@DisplayName("4: プレイヤーを消すと、そのプレイヤーのフラグも消える")
	void deletingPlayerDeletesFlags() {
		UUID id = insertPlayer("ゆき", "female", 1);
		insertPlayerFlag(id, "decided_to_search");

		jdbc.sql("delete from player where player_id = :id").param("id", id).update();

		assertThat(countPlayerFlags(id)).isZero();
	}

	@Test
	@DisplayName("5: 物語のデータを入れ直しても、プレイヤーとフラグは残り、物語の件数も同じ")
	void reloadingStoryDataKeepsPlayerData() {
		UUID id = insertPlayer("ゆき", "female", 1);
		insertPlayerFlag(id, "decided_to_search");
		List<Integer> storyRowsBefore = countStoryRows();

		// 物語を直して置き直したときと同じく、R__story_data.sql をもう一度流す
		new ResourceDatabasePopulator(false, false, "UTF-8",
				new ClassPathResource("db/migration/R__story_data.sql")).execute(dataSource);

		Integer players = jdbc.sql("select count(*) from player where player_id = :id").param("id", id)
				.query(Integer.class).single();
		assertThat(players).isEqualTo(1);
		assertThat(countPlayerFlags(id)).isEqualTo(1);
		assertThat(countStoryRows()).isEqualTo(storyRowsBefore);
	}

	private UUID insertPlayer(String name, String gender, int currentLoop) {
		return jdbc.sql("""
				insert into player (gender, name, current_loop, cleared_loop, location_key, x, y)
				values (:gender, :name, :loop, 0, 'home', 1, 1)
				returning player_id
				""").param("gender", gender).param("name", name).param("loop", currentLoop)
				.query(UUID.class).single();
	}

	private void insertPlayerFlag(UUID id, String flagKey) {
		jdbc.sql("insert into player_flag (player_id, flag_key) values (:id, :flag)")
				.param("id", id).param("flag", flagKey).update();
	}

	private int countPlayerFlags(UUID id) {
		return jdbc.sql("select count(*) from player_flag where player_id = :id").param("id", id)
				.query(Integer.class).single();
	}

	private List<Integer> countStoryRows() {
		// 表の名前は上の決まった一覧からだけ入れるので、SQL に直接つないでも安全
		return STORY_TABLES.stream()
				.map(table -> jdbc.sql("select count(*) from " + table).query(Integer.class).single())
				.toList();
	}

}
