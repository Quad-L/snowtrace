package io.github.quadl.snowtrace.player;

import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;

import io.github.quadl.snowtrace.error.ApiException;

/**
 * ルールに合った名前（詳細設計 4.4）。ひらがな・カタカナ・漢字で 1〜10 文字。合わない値では作れない。
 * String のままにせず型にしておくと、PlayerName を受け取るメソッドには、確かめ済みの名前しか渡せない。
 */
public record PlayerName(String value) {

	/**
	 * ぁ-ゖ: ひらがな、ゝゞ: ひらがなの繰り返し記号、ァ-ヺ: カタカナ、ー-ヾ: 長音とカタカナの繰り返し記号、
	 * \p{IsHan}: 漢字（「々」も含む）。正規表現は文字を 1 つずつ数えるので、「𠮷」も 1 文字になる。
	 */
	private static final Pattern RULE = Pattern.compile("[ぁ-ゖゝゞァ-ヺー-ヾ\\p{IsHan}]{1,10}");

	public PlayerName {
		if (value == null) {
			throw invalid();
		}
		// 前後の空白（全角も）は取る。日本語入力で最後に入った空白は目に見えず、断られても理由が分からないため
		value = value.strip();
		if (!RULE.matcher(value).matches()) {
			throw invalid();
		}
	}

	private static ApiException invalid() {
		return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_NAME",
				"名前は、ひらがな・カタカナ・漢字で 1〜10 文字にしてください");
	}

}
