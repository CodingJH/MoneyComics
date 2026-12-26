package com.moneycomics.content;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** 실제 Oracle에 연결해 조회를 확인한다. 읽기만 하며, 빈 DB면 앱 시작 과정에서 초기 데이터가 들어간다. */
@SpringBootTest
@ActiveProfiles("oracle")
@EnabledIfEnvironmentVariable(named = "MONEYCOMICS_DB_PASSWORD", matches = ".+")
class OracleContentTests {

	@Autowired
	ContentRepository repository;

	@Test
	void readsAllContent() {
		assertThat(repository.channel().since()).hasYear(2021);
		assertThat(repository.programs()).isNotEmpty();
		assertThat(repository.videos("", null)).isNotEmpty()
				.isSortedAccordingTo((a, b) -> b.publishedAt().compareTo(a.publishedAt()));
	}

	@Test
	void filtersInSql() {
		assertThat(repository.videos("", Video.Type.LIVE)).allMatch(v -> v.type() == Video.Type.LIVE);
		Video any = repository.videos("", null).getFirst();
		assertThat(repository.videos(any.title(), any.type())).contains(any);
	}
}
