package io.github.quadl.snowtrace.player;

import java.util.Set;
import java.util.UUID;

import io.github.quadl.snowtrace.condition.Gender;
import io.github.quadl.snowtrace.condition.PlayerSnapshot;
import io.github.quadl.snowtrace.story.Position;

/** プレイヤー（DB の 1 人分）。立っているフラグも持つ。あとから変わらない。 */
public record Player(UUID id, PlayerName name, Gender gender, int currentLoop, int clearedLoop,
		String locationKey, Position position, Set<String> flags) {

	public Player {
		flags = Set.copyOf(flags);
	}

	/** 条件の判定（モジュール 1）に渡す形。 */
	public PlayerSnapshot snapshot() {
		return new PlayerSnapshot(gender, currentLoop, flags);
	}

}
