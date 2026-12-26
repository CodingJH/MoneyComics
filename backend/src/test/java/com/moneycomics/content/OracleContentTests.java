package com.moneycomics.content;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** 실제 Oracle에서 SQL을 확인한다. 테스트가 쓴 내용은 끝나면 되돌린다(롤백). */
@SpringBootTest(properties = "youtube.sync-enabled=false")
@ActiveProfiles("oracle")
@Transactional
@EnabledIfEnvironmentVariable(named = "MONEYCOMICS_DB_PASSWORD", matches = ".+")
class OracleContentTests {

	@Autowired
	ContentRepository repository;

	@Test
	void readsAllContent() {
		assertThat(repository.channel().since()).hasYear(2021);
		assertThat(repository.programs()).isNotEmpty();
		VideoPage page = repository.videos(query("", null, ""));
		assertThat(page.total()).isGreaterThanOrEqualTo(page.items().size());
		assertThat(page.items()).isNotEmpty()
				.isSortedAccordingTo((a, b) -> b.publishedAt().compareTo(a.publishedAt()));
	}

	@Test
	void savesUpdatesAndLinksVideos() {
		String program = repository.programs().getFirst().playlistId();
		String longText = "가".repeat(5000);
		Instant future = Instant.parse("2099-01-01T00:00:00Z");
		Video a = new Video("test-a", "테스트 100% 영상", longText, future, 1, 65, Video.Type.VIDEO);
		Video b = new Video("test-b", "테스트 둘", null, future.minusSeconds(60), 2, null, Video.Type.LIVE);
		repository.saveVideos(List.of(a, b));
		repository.addProgramVideos(program, List.of("test-a", "test-b"));
		repository.addProgramVideos(program, List.of("test-a"));

		assertThat(repository.video("test-a")).contains(a);
		assertThat(repository.videos(query("100%", null, program)).items()).containsExactly(a.withoutDescription());
		assertThat(repository.related("test-a", 3).getFirst().youtubeId()).isEqualTo("test-b");
		assertThat(repository.programs().getFirst().coverVideoId()).isEqualTo("test-a");

		repository.saveVideos(List.of(new Video("test-a", "바뀐 제목", "", future, 9, null, Video.Type.VIDEO)));
		Video updated = repository.video("test-a").orElseThrow();
		assertThat(updated.title()).isEqualTo("바뀐 제목");
		assertThat(updated.views()).isEqualTo(9);
		assertThat(updated.durationSec()).isEqualTo(65);
	}

	private static VideoQuery query(String q, Video.Type type, String program) {
		return new VideoQuery(q, type, program, VideoQuery.Sort.LATEST, 1, 24);
	}
}
