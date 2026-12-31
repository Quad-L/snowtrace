package io.github.quadl.snowtrace.player;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.quadl.snowtrace.condition.Gender;
import io.github.quadl.snowtrace.story.Position;
import io.github.quadl.snowtrace.story.Story;

/** はじめから始める、探す（詳細設計 4.6）。トランザクションの区切りもここで決める。 */
@Service
public class PlayerService {

	/** 最初の場所。マスは仮の値で、地形を作るとき（モジュール 6）に直す。 */
	public static final String START_LOCATION_KEY = "home";
	public static final Position START_POSITION = new Position(5, 4);

	private static final Logger log = LoggerFactory.getLogger(PlayerService.class);

	private final PlayerRepository repository;
	private final Story story;

	public PlayerService(PlayerRepository repository, Story story) {
		this.repository = repository;
		this.story = story;
	}

	/** 古い ID があれば消し、最初の場所に新しいプレイヤーを作る。消すのと作るのは、両方できるか、両方しないか。 */
	@Transactional
	public UUID start(Optional<UUID> oldId, PlayerName name, Gender gender) {
		oldId.ifPresent(repository::delete);
		return repository.insert(name, gender, START_LOCATION_KEY, START_POSITION);
	}

	/** 読み出し、物語に合わない値を直して返す。DB は書き換えない。 */
	public Optional<Player> find(UUID id) {
		return repository.find(id).map(this::fitToStory);
	}

	/** 物語を直して置き直すと、保存済みの場所やフラグが物語から消えていることがある（基本設計 2.6）。 */
	private Player fitToStory(Player player) {
		Set<String> flags = player.flags().stream()
				.filter(story::hasFlag)
				.collect(Collectors.toUnmodifiableSet());
		String locationKey = player.locationKey();
		Position position = player.position();
		if (story.location(locationKey).isEmpty()) {
			// プレイヤーの名前と ID はログに書かない
			log.warn("物語にない場所にいたので、最初の場所に戻した: {}", locationKey);
			locationKey = START_LOCATION_KEY;
			position = START_POSITION;
		}
		return new Player(player.id(), player.name(), player.gender(), player.currentLoop(),
				player.clearedLoop(), locationKey, position, flags);
	}

}
