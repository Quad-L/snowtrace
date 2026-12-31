package io.github.quadl.snowtrace.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import io.github.quadl.snowtrace.TestcontainersConfiguration;
import io.github.quadl.snowtrace.condition.Gender;
import io.github.quadl.snowtrace.story.LocationExit;
import io.github.quadl.snowtrace.story.Position;
import io.github.quadl.snowtrace.story.Story;
import io.github.quadl.snowtrace.story.Target;

/**
 * はじめから始める・探す（詳細設計 4.6）を、本物の DB で確かめる。
 * No. 3 でトランザクションの取り消しを確かめるため、このクラスには @Transactional を付けない
 * （付けると、テスト全体が 1 つのトランザクションになり、途中の取り消しが見えなくなる）。
 * 作ったプレイヤーは残るが、ほかのテストは自分で作ったプレイヤーだけを見るので影響しない。
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PlayerServiceTest {

	private static final PlayerName HARUKA = new PlayerName("はるか");

	@Autowired
	PlayerService service;

	/** 本物の PlayerRepository を包んだもの。No. 3 でだけ、わざと失敗させる。 */
	@MockitoSpyBean
	PlayerRepository repository;

	@Autowired
	Story story;

	@Autowired
	JdbcClient jdbc;

	@Test
	@DisplayName("1: 始めてから探すと、最初の状態になっている")
	void startCreatesNewPlayer() {
		UUID id = service.start(Optional.empty(), HARUKA, Gender.FEMALE);

		Player player = service.find(id).orElseThrow();
		assertThat(player.id()).isEqualTo(id);
		assertThat(player.name()).isEqualTo(HARUKA);
		assertThat(player.gender()).isEqualTo(Gender.FEMALE);
		assertThat(player.currentLoop()).isEqualTo(1);
		assertThat(player.clearedLoop()).isZero();
		assertThat(player.locationKey()).isEqualTo(PlayerService.START_LOCATION_KEY);
		assertThat(player.position()).isEqualTo(PlayerService.START_POSITION);
		assertThat(player.flags()).isEmpty();
	}

	@Test
	@DisplayName("2: 古い ID を渡して始めると、古いプレイヤーとフラグが消え、ほかのプレイヤーは残る")
	void startWithOldIdReplacesOnlyThatPlayer() {
		UUID oldId = service.start(Optional.empty(), HARUKA, Gender.FEMALE);
		setFlag(oldId, "decided_to_search");
		UUID otherId = service.start(Optional.empty(), new PlayerName("ゆうと"), Gender.MALE);

		UUID newId = service.start(Optional.of(oldId), HARUKA, Gender.FEMALE);

		assertThat(newId).isNotEqualTo(oldId);
		assertThat(service.find(oldId)).isEmpty();
		assertThat(countFlags(oldId)).isZero();
		assertThat(service.find(otherId)).isPresent();
		assertThat(service.find(newId)).isPresent();
	}

	@Test
	@DisplayName("3: 作るところで失敗すると、古いプレイヤーは消えずに残る")
	void failedStartKeepsOldPlayer() {
		UUID oldId = service.start(Optional.empty(), HARUKA, Gender.FEMALE);
		doThrow(new IllegalStateException("わざと失敗させる")).when(repository).insert(any(), any(), any(), any());

		assertThatThrownBy(() -> service.start(Optional.of(oldId), HARUKA, Gender.FEMALE))
				.isInstanceOf(IllegalStateException.class);

		assertThat(service.find(oldId)).isPresent();
	}

	@Test
	@DisplayName("4: 立てたフラグを 2 つとも読め、snapshot にも入っている")
	void findReadsFlags() {
		UUID id = service.start(Optional.empty(), HARUKA, Gender.FEMALE);
		setFlag(id, "decided_to_search");
		setFlag(id, "talked_to_friend");

		Player player = service.find(id).orElseThrow();

		assertThat(player.flags()).containsExactlyInAnyOrder("decided_to_search", "talked_to_friend");
		assertThat(player.snapshot().hasFlag("talked_to_friend")).isTrue();
		assertThat(player.snapshot().gender()).isEqualTo(Gender.FEMALE);
		assertThat(player.snapshot().currentLoop()).isEqualTo(1);
	}

	@Test
	@DisplayName("5: いる場所が物語にないときは、最初の場所に戻し、フラグは残す")
	void unknownLocationFallsBackToStart() {
		UUID id = service.start(Optional.empty(), HARUKA, Gender.FEMALE);
		setFlag(id, "decided_to_search");
		jdbc.sql("update player set location_key = 'no_such_place', x = 9, y = 9 where player_id = :id")
				.param("id", id).update();

		Player player = service.find(id).orElseThrow();

		assertThat(player.locationKey()).isEqualTo(PlayerService.START_LOCATION_KEY);
		assertThat(player.position()).isEqualTo(PlayerService.START_POSITION);
		assertThat(player.flags()).containsExactly("decided_to_search");
	}

	@Test
	@DisplayName("6: 物語にないフラグは除く")
	void unknownFlagsAreIgnored() {
		UUID id = service.start(Optional.empty(), HARUKA, Gender.FEMALE);
		setFlag(id, "decided_to_search");
		setFlag(id, "no_such_flag");

		Player player = service.find(id).orElseThrow();

		assertThat(player.flags()).containsExactly("decided_to_search");
	}

	@Test
	@DisplayName("7: 最初の場所は物語にあり、人・物・出入口と重ならない")
	void startPositionIsValid() {
		String start = PlayerService.START_LOCATION_KEY;
		assertThat(story.location(start)).isPresent();

		List<Position> occupied = new ArrayList<>();
		story.targetsAt(start).stream().map(Target::position).forEach(occupied::add);
		story.exitsAt(start).stream().map(LocationExit::position).forEach(occupied::add);
		assertThat(occupied).doesNotContain(PlayerService.START_POSITION);
	}

	@Test
	@DisplayName("8: いない ID を探すと空")
	void findUnknownIdIsEmpty() {
		assertThat(service.find(UUID.randomUUID())).isEmpty();
	}

	private void setFlag(UUID id, String flagKey) {
		jdbc.sql("insert into player_flag (player_id, flag_key) values (:id, :flag)")
				.param("id", id).param("flag", flagKey).update();
	}

	private int countFlags(UUID id) {
		return jdbc.sql("select count(*) from player_flag where player_id = :id").param("id", id)
				.query(Integer.class).single();
	}

}
