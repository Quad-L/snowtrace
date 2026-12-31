package io.github.quadl.snowtrace.error;

import org.springframework.http.HttpStatus;

/** 送られたものの確かめで合わなかったときに投げる。状態コードと、返すエラーの形を持つ。 */
public class ApiException extends RuntimeException {

	private final HttpStatus status;
	private final ApiError error;

	public ApiException(HttpStatus status, String code, String message) {
		super(code);   // ログに出る文は code だけにする（message は画面向けなので）
		this.status = status;
		this.error = new ApiError(code, message);
	}

	public HttpStatus status() {
		return status;
	}

	public ApiError error() {
		return error;
	}

}
