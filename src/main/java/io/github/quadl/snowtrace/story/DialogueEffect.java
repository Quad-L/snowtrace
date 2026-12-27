package io.github.quadl.snowtrace.story;

/** 会話が終わったときの結果。種類はここにある 2 つだけ。 */
public sealed interface DialogueEffect {

	/** フラグを立てる。 */
	record SetFlag(String flagKey) implements DialogueEffect {
	}

	/** 結末へ進む。 */
	record Ending() implements DialogueEffect {
	}

}
