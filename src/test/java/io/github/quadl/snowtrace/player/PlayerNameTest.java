package io.github.quadl.snowtrace.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

import io.github.quadl.snowtrace.error.ApiException;

/** 名前のルール（詳細設計 4.4）を確かめる。DB も Spring も使わない。 */
class PlayerNameTest {

	@ParameterizedTest(name = "1: 「{0}」は名前にできる")
	@ValueSource(strings = { "はるか", "ユーリ", "佐々", "ゆきみがはらのはるか", "𠮷𠮷𠮷𠮷𠮷𠮷𠮷𠮷𠮷𠮷" })
	void acceptsValidNames(String value) {
		assertThat(new PlayerName(value).value()).isEqualTo(value);
	}

	@ParameterizedTest(name = "2: 「{0}」は名前にできない")
	@NullAndEmptySource
	@ValueSource(strings = { " ", "　", "ゆきみがはらのはるかさ", "𠮷𠮷𠮷𠮷𠮷𠮷𠮷𠮷𠮷𠮷𠮷", "Haru", "ﾊﾙｶ", "㋐", "<b>",
			"は るか" })
	void rejectsInvalidNames(String value) {
		ApiException e = catchThrowableOfType(ApiException.class, () -> new PlayerName(value));

		assertThat(e).as("例外が投げられること").isNotNull();
		assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(e.error().code()).isEqualTo("INVALID_NAME");
	}

	@Test
	@DisplayName("3: 前後の半角・全角の空白は取り除く")
	void stripsSurroundingSpaces() {
		assertThat(new PlayerName(" 　はるか　 ").value()).isEqualTo("はるか");
	}

}
