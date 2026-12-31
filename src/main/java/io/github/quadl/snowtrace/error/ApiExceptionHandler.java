package io.github.quadl.snowtrace.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * 例外を、決まった形の JSON（ApiError）に変える（詳細設計 4.8）。
 * Spring に用意された土台（ResponseEntityExceptionHandler）を引き継ぐので、
 * 読めない JSON や使えない方法などは、元の状態コード（400、405 など）のまま返る。
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	private static final ApiError INVALID_REQUEST = new ApiError("INVALID_REQUEST", "送られた内容が正しくありません");
	private static final ApiError INTERNAL_ERROR = new ApiError("INTERNAL_ERROR",
			"サーバーで問題が起きました。少し待ってから、もう一度お試しください");

	/** 確かめで合わなかったとき。持っている状態コードとエラーの形を返す。 */
	@ExceptionHandler(ApiException.class)
	ResponseEntity<ApiError> handleApiException(ApiException e) {
		return ResponseEntity.status(e.status()).body(e.error());
	}

	/** 思わぬ失敗。詳しい中身はログにだけ残し、返さない。 */
	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiError> handleUnexpected(Exception e) {
		log.error("思わぬ失敗", e);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(INTERNAL_ERROR);
	}

	/** Spring が出す例外（土台が扱うもの）の、返す中身だけを決まった形にする。 */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		ApiError error = statusCode.is5xxServerError() ? INTERNAL_ERROR : INVALID_REQUEST;
		return ResponseEntity.status(statusCode).headers(headers).body(error);
	}

}
