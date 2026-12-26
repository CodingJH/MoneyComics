package com.moneycomics.content;

import java.io.IOException;
import java.io.InputStream;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

/** DB 없이 실행할 때 쓰는 저장소이자 Oracle의 초기 데이터. data/content.json을 시작할 때 한 번 읽는다. */
@Repository
public class JsonContentRepository implements ContentRepository {

	private record Content(Channel channel, List<Program> programs, List<Video> videos) {
	}

	private final Content content;

	JsonContentRepository(JsonMapper mapper) throws IOException {
		try (InputStream in = new ClassPathResource("data/content.json").getInputStream()) {
			Content loaded = mapper.readValue(in, Content.class);
			this.content = new Content(loaded.channel(), List.copyOf(loaded.programs()),
					loaded.videos().stream().sorted(Comparator.comparing(Video::publishedAt).reversed()).toList());
		}
	}

	@Override
	public Channel channel() {
		return content.channel();
	}

	@Override
	public List<Program> programs() {
		return content.programs();
	}

	@Override
	public List<Video> videos(String q, Video.Type type) {
		String keyword = q.toLowerCase(Locale.ROOT);
		return content.videos().stream()
				.filter(v -> type == null || v.type() == type)
				.filter(v -> v.title().toLowerCase(Locale.ROOT).contains(keyword))
				.toList();
	}
}
