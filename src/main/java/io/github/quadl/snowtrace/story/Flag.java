package io.github.quadl.snowtrace.story;

/**
 * フラグ。
 *
 * @param memo 手がかりの一覧に出す文。出さないなら null
 * @param memoOrder 一覧での順番。memo が null なら null
 */
public record Flag(String key, String description, String memo, Integer memoOrder) {
}
