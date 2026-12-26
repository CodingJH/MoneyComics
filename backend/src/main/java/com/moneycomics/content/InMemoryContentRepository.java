package com.moneycomics.content;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

/** DB 없이 실행할 때 쓰는 저장소이자 Oracle의 초기 데이터. data/content.json으로 시작하고, 바뀐 내용은 종료하면 사라진다. */
@Repository
public class InMemoryContentRepository implements ContentRepository {

	private record Content(Channel channel, List<Program> programs, List<Video> videos) {
	}

	private static final Comparator<Video> LATEST = Comparator.comparing(Video::publishedAt).reversed()
			.thenComparing(Video::youtubeId);

	private static final Comparator<Video> POPULAR = Comparator.comparingLong(Video::views).reversed()
			.thenComparing(LATEST);

	private final List<Program> programs;

	private final Map<String, Video> videos = new LinkedHashMap<>();

	private final Map<String, Set<String>> programVideos = new LinkedHashMap<>();

	private Channel channel;

	InMemoryContentRepository(JsonMapper mapper) throws IOException {
		try (InputStream in = new ClassPathResource("data/content.json").getInputStream()) {
			Content initial = mapper.readValue(in, Content.class);
			this.channel = initial.channel();
			this.programs = List.copyOf(initial.programs());
			initial.videos().forEach(v -> videos.put(v.youtubeId(), v));
		}
	}

	/** 저장된 모든 영상. */
	public synchronized List<Video> allVideos() {
		return List.copyOf(videos.values());
	}

	@Override
	public synchronized Channel channel() {
		return channel;
	}

	@Override
	public synchronized List<Program> programs() {
		return programs.stream().map(p -> {
			String cover = idsOf(p.playlistId()).stream().map(videos::get).min(LATEST).map(Video::youtubeId).orElse(null);
			return new Program(p.playlistId(), p.name(), p.description(), cover);
		}).toList();
	}

	@Override
	public synchronized VideoPage videos(VideoQuery query) {
		String keyword = query.q().toLowerCase(Locale.ROOT);
		List<Video> found = videos.values().stream()
				.filter(v -> query.type() == null || v.type() == query.type())
				.filter(v -> query.program().isEmpty() || idsOf(query.program()).contains(v.youtubeId()))
				.filter(v -> v.title().toLowerCase(Locale.ROOT).contains(keyword))
				.sorted(query.sort() == VideoQuery.Sort.POPULAR ? POPULAR : LATEST)
				.toList();
		List<Video> items = found.stream().skip(query.offset()).limit(query.size()).map(Video::withoutDescription).toList();
		return new VideoPage(items, found.size(), query.page(), query.size());
	}

	@Override
	public synchronized Optional<Video> video(String youtubeId) {
		return Optional.ofNullable(videos.get(youtubeId));
	}

	@Override
	public synchronized List<Video> related(String youtubeId, int limit) {
		Video base = videos.get(youtubeId);
		if (base == null) {
			return List.of();
		}
		Set<String> sameProgram = new LinkedHashSet<>();
		programVideos.values().stream().filter(ids -> ids.contains(youtubeId)).forEach(sameProgram::addAll);
		return videos.values().stream()
				.filter(v -> !v.youtubeId().equals(youtubeId))
				.filter(v -> (v.type() == Video.Type.SHORTS) == (base.type() == Video.Type.SHORTS))
				.sorted(Comparator.comparing((Video v) -> !sameProgram.contains(v.youtubeId())).thenComparing(LATEST))
				.limit(limit).map(Video::withoutDescription).toList();
	}

	@Override
	public synchronized void saveVideos(List<Video> newVideos) {
		for (Video v : newVideos) {
			Video old = videos.get(v.youtubeId());
			Integer duration = v.durationSec() == null && old != null ? old.durationSec() : v.durationSec();
			videos.put(v.youtubeId(), new Video(v.youtubeId(), v.title(), v.description(), v.publishedAt(), v.views(),
					duration, v.type()));
		}
	}

	@Override
	public synchronized void addProgramVideos(String playlistId, List<String> youtubeIds) {
		programVideos.computeIfAbsent(playlistId, k -> new LinkedHashSet<>()).addAll(youtubeIds);
	}

	@Override
	public synchronized void saveChannelStats(String subscribers, String videoCount, LocalDate asOf) {
		channel = new Channel(channel.name(), channel.tagline(), channel.url(), channel.contactEmail(), subscribers,
				videoCount, channel.since(), asOf);
	}

	private List<String> idsOf(String playlistId) {
		return new ArrayList<>(programVideos.getOrDefault(playlistId, Set.of())).stream().filter(videos::containsKey).toList();
	}
}
