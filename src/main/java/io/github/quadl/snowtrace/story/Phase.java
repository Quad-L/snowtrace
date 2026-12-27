package io.github.quadl.snowtrace.story;

/** 時間帯の種類。 */
public enum Phase {

	MORNING("morning"),
	NOON("noon"),
	EVENING("evening");

	private final String dbValue;

	Phase(String dbValue) {
		this.dbValue = dbValue;
	}

	/** DB の値から定数を作る。知らない値なら例外を投げる。 */
	public static Phase fromDbValue(String value) {
		for (Phase phase : values()) {
			if (phase.dbValue.equals(value)) {
				return phase;
			}
		}
		throw new IllegalArgumentException("知らない時間帯です: " + value);
	}

}
