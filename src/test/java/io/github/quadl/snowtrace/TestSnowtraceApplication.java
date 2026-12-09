package io.github.quadl.snowtrace;

import org.springframework.boot.SpringApplication;

public class TestSnowtraceApplication {

	public static void main(String[] args) {
		SpringApplication.from(SnowtraceApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
