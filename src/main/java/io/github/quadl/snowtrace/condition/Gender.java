package io.github.quadl.snowtrace.condition;

/** 主人公の性別。 */
public enum Gender {

	MALE("male"),
	FEMALE("female");

	private final String dbValue;

	Gender(String dbValue) {
		this.dbValue = dbValue;
	}

	/** DB に書く値。 */
	public String dbValue() {
		return dbValue;
	}

	/** DB の値から定数を作る。知らない値なら例外を投げる。 */
	public static Gender fromDbValue(String value) {
		for (Gender gender : values()) {
			if (gender.dbValue.equals(value)) {
				return gender;
			}
		}
		throw new IllegalArgumentException("知らない性別です: " + value);
	}

}
