package io.github.quadl.snowtrace.error;

/** API のエラーの形（基本設計 3.6）。code は画面のプログラムが見分ける記号、message はそのまま画面に出せる文。 */
public record ApiError(String code, String message) {
}
