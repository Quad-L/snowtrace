package io.github.quadl.snowtrace.spike;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * スパイク用: アプリが動き、DB につながっていることをブラウザで確かめる。
 * スパイクが終わったら、このパッケージごと消す。
 */
@RestController
class HelloController {

	private final JdbcClient jdbcClient;

	HelloController(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	@GetMapping("/api/hello")
	Hello hello() {
		String message = jdbcClient.sql("select message from spike_check where id = 1")
				.query(String.class)
				.single();
		String database = jdbcClient.sql("show server_version")
				.query(String.class)
				.single();
		return new Hello(message, database);
	}

	record Hello(String message, String database) {
	}

}
