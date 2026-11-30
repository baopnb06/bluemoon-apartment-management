package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class DemoApplicationTests {

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void contextLoads() {
		var baseline = jdbc.queryForList("""
				SELECT type
				FROM flyway_schema_history
				WHERE version = '1' AND success = 1
				""", String.class);

		assertThat(baseline).singleElement().isIn("SQL", "BASELINE");
		assertThat(jdbc.queryForList("""
				SELECT type
				FROM flyway_schema_history
				WHERE version IN ('2', '3') AND success = 1 AND checksum IS NOT NULL
				ORDER BY version
				""", String.class)).containsExactly("SQL", "SQL");
	}

}
