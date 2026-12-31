package io.github.quadl.snowtrace.player;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.ResponseCookie;

/** 匿名 ID を入れる Cookie の読み方と作り方（詳細設計 4.7）。 */
public final class PlayerCookie {

	public static final String NAME = "snowtrace_player";

	/** Chrome が認める一番長い期間。GET /api/players/me のたびに付け直すので、遊んでいる限り切れない。 */
	static final Duration MAX_AGE = Duration.ofDays(400);

	private PlayerCookie() {
	}

	/** Cookie の値から ID を読む。ない、または ID の形でなければ空（書き換えられた値で 500 を返さないため）。 */
	public static Optional<UUID> parse(String value) {
		if (value == null) {
			return Optional.empty();
		}
		try {
			return Optional.of(UUID.fromString(value));
		} catch (IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	public static ResponseCookie create(UUID id) {
		return ResponseCookie.from(NAME, id.toString())
				.httpOnly(true)     // JavaScript から読めない
				.secure(true)       // 暗号化した通信でだけ送る（localhost は例外として認められる）
				.sameSite("Lax")    // 別のサイトからの送信に付かない
				.path("/api")       // 画面のファイルや絵を取るときには送らない
				.maxAge(MAX_AGE)
				.build();
	}

}
