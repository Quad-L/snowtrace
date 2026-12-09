package io.github.quadl.snowtrace;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * スパイク用: DB につながり、Flyway が表を作れるかを確かめる。
 * テスト用の PostgreSQL は Testcontainers が使い捨てのコンテナで起動する。
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DatabaseConnectionTests {

	@Autowired
	JdbcClient jdbcClient;

	@Test
	void flywayCreatesSpikeTable() {
		Integer count = jdbcClient.sql("select count(*) from spike_check")
				.query(Integer.class)
				.single();

		assertThat(count).isEqualTo(1);
	}

	@Test
	void databaseIsPostgres18() {
		String version = jdbcClient.sql("show server_version")
				.query(String.class)
				.single();

		assertThat(version).startsWith("18.");
	}

}
