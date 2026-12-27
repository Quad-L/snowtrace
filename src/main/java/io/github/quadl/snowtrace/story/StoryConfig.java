package io.github.quadl.snowtrace.story;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 起動時に物語のデータを 1 回だけ読み、ほかの部品に渡せるようにする。 */
@Configuration
public class StoryConfig {

	@Bean
	public Story story(StoryLoader loader) {
		return loader.load();
	}

}
