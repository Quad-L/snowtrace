package io.github.quadl.snowtrace.story;

/** 話しかけたり調べたりする相手の種類。 */
public enum TargetKind {

	PERSON("person"),
	OBJECT("object");

	private final String dbValue;

	TargetKind(String dbValue) {
		this.dbValue = dbValue;
	}

	/** DB の値から定数を作る。知らない値なら例外を投げる。 */
	public static TargetKind fromDbValue(String value) {
		for (TargetKind kind : values()) {
			if (kind.dbValue.equals(value)) {
				return kind;
			}
		}
		throw new IllegalArgumentException("知らない人・物の種類です: " + value);
	}

}
