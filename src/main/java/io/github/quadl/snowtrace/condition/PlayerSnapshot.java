package io.github.quadl.snowtrace.condition;

import java.util.Objects;
import java.util.Set;

/** 条件を判定するときに見る、プレイヤーのその時点の状態。あとから変わらない。 */
public record PlayerSnapshot(Gender gender, int currentLoop, Set<String> flags) {

	public PlayerSnapshot {
		Objects.requireNonNull(gender, "gender");
		if (currentLoop < 1) {
			throw new IllegalArgumentException("周回は 1 以上です: " + currentLoop);
		}
		// 呼んだ側が元の Set を書き換えても影響しないように写し取る（null なら NullPointerException）
		flags = Set.copyOf(flags);
	}

	public boolean hasFlag(String flagKey) {
		return flags.contains(flagKey);
	}

}
