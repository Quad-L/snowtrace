package io.github.quadl.snowtrace.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import io.github.quadl.snowtrace.TestcontainersConfiguration;

/**
 * プレイヤーの API（詳細設計 4.2・4.7・4.8）を、MockMvc で呼んで確かめる。
 * MockMvc は、本物の通信をせずに、API を呼んだのと同じことを Spring の中で行う。
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class PlayerControllerTest {

	private static final String COOKIE = PlayerCookie.NAME;

	private static final String HARUKA = """
			{ "gender": "female", "name": "はるか" }
			""";

	@Autowired
	MockMvc mvc;

	/** 本物の PlayerService を包んだもの。No. 9 でだけ、わざと思わぬ例外を投げさせる。 */
	@MockitoSpyBean
	PlayerService service;

	@Test
	@DisplayName("1: Cookie なしで GET /me は 404")
	void meWithoutCookieIsNotFound() throws Exception {
		mvc.perform(get("/api/players/me"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PLAYER_NOT_FOUND"));
	}

	@Test
	@DisplayName("2: POST のあと、もらった Cookie で GET /me は 200。GET でも Cookie が付け直される")
	void startThenMe() throws Exception {
		Cookie cookie = start(HARUKA);

		mvc.perform(get("/api/players/me").cookie(cookie))
				.andExpect(status().isOk())
				.andExpect(cookie().value(COOKIE, cookie.getValue()));
	}

	@Test
	@DisplayName("3: POST の Cookie の属性")
	void cookieAttributes() throws Exception {
		mvc.perform(post("/api/players").contentType(MediaType.APPLICATION_JSON).content(HARUKA))
				.andExpect(status().isCreated())
				.andExpect(cookie().httpOnly(COOKIE, true))
				.andExpect(cookie().secure(COOKIE, true))
				.andExpect(cookie().sameSite(COOKIE, "Lax"))
				.andExpect(cookie().path(COOKIE, "/api"))
				.andExpect(cookie().maxAge(COOKIE, 400 * 24 * 60 * 60));
	}

	@Test
	@DisplayName("4a: ID の形でない Cookie は 404")
	void malformedCookieIsNotFound() throws Exception {
		mvc.perform(get("/api/players/me").cookie(new Cookie(COOKIE, "not-a-uuid")))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PLAYER_NOT_FOUND"));
	}

	@Test
	@DisplayName("4b: 当たるプレイヤーがいない ID は 404")
	void unknownIdIsNotFound() throws Exception {
		mvc.perform(get("/api/players/me").cookie(new Cookie(COOKIE, UUID.randomUUID().toString())))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PLAYER_NOT_FOUND"));
	}

	@Test
	@DisplayName("5a: 名前が合わなければ 400 INVALID_NAME。Cookie は付かない")
	void invalidName() throws Exception {
		expectBadRequest("""
				{ "gender": "female", "name": "Haru" }
				""", "INVALID_NAME");
	}

	@Test
	@DisplayName("5b: 性別が合わなければ 400 INVALID_GENDER")
	void invalidGender() throws Exception {
		expectBadRequest("""
				{ "gender": "man", "name": "はるか" }
				""", "INVALID_GENDER");
	}

	@Test
	@DisplayName("5c: 性別がなければ 400 INVALID_GENDER")
	void missingGender() throws Exception {
		expectBadRequest("""
				{ "name": "はるか" }
				""", "INVALID_GENDER");
	}

	@Test
	@DisplayName("6: 壊れた JSON は 400 INVALID_REQUEST")
	void brokenJson() throws Exception {
		expectBadRequest("{ \"gender\": ", "INVALID_REQUEST");
	}

	@Test
	@DisplayName("7: Cookie を付けてもう一度 POST すると ID が変わり、古い Cookie では 404")
	void restartReplacesPlayer() throws Exception {
		Cookie first = start(HARUKA);

		Cookie second = mvc.perform(post("/api/players").cookie(first)
				.contentType(MediaType.APPLICATION_JSON).content(HARUKA))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getCookie(COOKIE);

		assertThat(second).isNotNull();
		assertThat(second.getValue()).isNotEqualTo(first.getValue());
		mvc.perform(get("/api/players/me").cookie(first)).andExpect(status().isNotFound());
		mvc.perform(get("/api/players/me").cookie(second)).andExpect(status().isOk());
	}

	@Test
	@DisplayName("8: 使えない方法（DELETE /api/players）は 405 で、500 にならない")
	void unsupportedMethod() throws Exception {
		mvc.perform(delete("/api/players"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

	@Test
	@DisplayName("9: サーバーの中で思わぬ例外が起きると 500 INTERNAL_ERROR。例外の文は返さない")
	void unexpectedExceptionIsHidden() throws Exception {
		doThrow(new IllegalStateException("返してはいけない中身")).when(service).find(any());

		mvc.perform(get("/api/players/me").cookie(new Cookie(COOKIE, UUID.randomUUID().toString())))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andExpect(content().string(not(containsString("返してはいけない中身"))));
	}

	private Cookie start(String body) throws Exception {
		Cookie cookie = mvc.perform(post("/api/players").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getCookie(COOKIE);
		assertThat(cookie).as("POST で Cookie が付くこと").isNotNull();
		return cookie;
	}

	private void expectBadRequest(String body, String code) throws Exception {
		mvc.perform(post("/api/players").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value(code))
				.andExpect(cookie().doesNotExist(COOKIE));
	}

}
