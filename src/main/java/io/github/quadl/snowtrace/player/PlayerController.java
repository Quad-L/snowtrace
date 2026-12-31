package io.github.quadl.snowtrace.player;

import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.quadl.snowtrace.condition.Gender;
import io.github.quadl.snowtrace.error.ApiException;

/** プレイヤーの API（詳細設計 4.2）。URL と PlayerService をつなぐ。 */
@RestController
@RequestMapping("/api/players")
class PlayerController {

	private final PlayerService service;

	PlayerController(PlayerService service) {
		this.service = service;
	}

	/** 進み具合があるか。あれば 200 で、Cookie の期限を延ばす。 */
	@GetMapping("/me")
	ResponseEntity<Void> me(@CookieValue(name = PlayerCookie.NAME, required = false) String cookie) {
		UUID id = PlayerCookie.parse(cookie)
				.flatMap(service::find)
				.map(Player::id)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PLAYER_NOT_FOUND", "進み具合がありません"));
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, PlayerCookie.create(id).toString())
				.build();
	}

	/** はじめから（やり直しも同じ）。古い進み具合は消す。 */
	@PostMapping
	ResponseEntity<Void> start(@CookieValue(name = PlayerCookie.NAME, required = false) String cookie,
			@RequestBody StartRequest request) {
		PlayerName name = new PlayerName(request.name());
		Gender gender = parseGender(request.gender());
		UUID id = service.start(PlayerCookie.parse(cookie), name, gender);
		// Cookie は、DB の保存が確定したあと（start が終わったあと）に付ける
		return ResponseEntity.status(HttpStatus.CREATED)
				.header(HttpHeaders.SET_COOKIE, PlayerCookie.create(id).toString())
				.build();
	}

	private static Gender parseGender(String value) {
		try {
			if (value != null) {
				return Gender.fromDbValue(value);
			}
		} catch (IllegalArgumentException e) {
			// 下で同じ例外にする
		}
		throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_GENDER", "性別を選んでください");
	}

	/** 送られてくる JSON の形。 */
	record StartRequest(String gender, String name) {
	}

}
