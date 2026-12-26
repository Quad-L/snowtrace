package io.github.quadl.snowtrace.condition;

import java.util.Objects;

/** 条件 1 つ。種類はここにある 4 つだけ。 */
public sealed interface Condition {

	boolean test(PlayerSnapshot player);

	/** フラグが立っている。 */
	record FlagOn(String flagKey) implements Condition {

		public FlagOn {
			requireFlagKey(flagKey);
		}

		@Override
		public boolean test(PlayerSnapshot player) {
			return player.hasFlag(flagKey);
		}

	}

	/** フラグが立っていない。 */
	record FlagOff(String flagKey) implements Condition {

		public FlagOff {
			requireFlagKey(flagKey);
		}

		@Override
		public boolean test(PlayerSnapshot player) {
			return !player.hasFlag(flagKey);
		}

	}

	/** 主人公の性別が一致する。 */
	record GenderIs(Gender gender) implements Condition {

		public GenderIs {
			Objects.requireNonNull(gender, "gender");
		}

		@Override
		public boolean test(PlayerSnapshot player) {
			return player.gender() == gender;
		}

	}

	/** 何周目かが一致する。 */
	record LoopIs(int loop) implements Condition {

		public LoopIs {
			if (loop < 1) {
				throw new IllegalArgumentException("周回は 1 以上です: " + loop);
			}
		}

		@Override
		public boolean test(PlayerSnapshot player) {
			return player.currentLoop() == loop;
		}

	}

	/** DB の 1 行（condition_item の kind と value）から条件を作る。正しくない値なら例外を投げる。 */
	static Condition fromDb(String kind, String value) {
		return switch (kind) {
			case "flag_on" -> new FlagOn(value);
			case "flag_off" -> new FlagOff(value);
			case "gender" -> new GenderIs(Gender.fromDbValue(value));
			// 数字でなければ NumberFormatException（IllegalArgumentException の一種）になる
			case "loop" -> new LoopIs(Integer.parseInt(value));
			default -> throw new IllegalArgumentException("知らない条件の種類です: " + kind);
		};
	}

	private static void requireFlagKey(String flagKey) {
		if (flagKey == null || flagKey.isBlank()) {
			throw new IllegalArgumentException("フラグの名前が空です");
		}
	}

}
