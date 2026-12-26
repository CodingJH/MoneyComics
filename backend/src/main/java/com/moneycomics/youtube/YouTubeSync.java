package com.moneycomics.youtube;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.moneycomics.content.ContentRepository;
import com.moneycomics.content.Program;
import com.moneycomics.content.Video;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 채널의 영상과 프로그램을 주기적으로 저장소에 반영한다. 일부가 실패해도 나머지는 계속하고 기존 데이터는 남긴다. */
@Component
class YouTubeSync {

	private static final Logger log = LoggerFactory.getLogger(YouTubeSync.class);

	private final ContentRepository repository;

	private final RssPlaylistReader rss;

	private final ApiPlaylistReader api;

	private final YouTubeProperties properties;

	YouTubeSync(ContentRepository repository, RssPlaylistReader rss, ApiPlaylistReader api, YouTubeProperties properties) {
		this.repository = repository;
		this.rss = rss;
		this.api = api;
		this.properties = properties;
	}

	@EventListener(ApplicationReadyEvent.class)
	void onStart() {
		if (properties.syncEnabled()) {
			sync();
		}
	}

	@Scheduled(initialDelayString = "${youtube.sync-interval}", fixedDelayString = "${youtube.sync-interval}")
	void onSchedule() {
		if (properties.syncEnabled()) {
			sync();
		}
	}

	synchronized void sync() {
		// 유형별 목록에서 확인한 유형. 프로그램 목록의 추정값보다 우선한다.
		Map<String, Video.Type> knownTypes = new HashMap<>();
		Map<String, Video.Type> byType = new LinkedHashMap<>();
		byType.put(properties.autoPlaylist("UULF"), Video.Type.VIDEO);
		byType.put(properties.autoPlaylist("UULP"), Video.Type.VIDEO);
		byType.put(properties.autoPlaylist("UUSH"), Video.Type.SHORTS);
		byType.put(properties.autoPlaylist("UULV"), Video.Type.LIVE);

		int failed = 0;
		for (Map.Entry<String, Video.Type> list : byType.entrySet()) {
			failed += attempt(list.getKey(), () -> {
				List<Video> videos = read(list.getKey()).stream().map(v -> v.withType(list.getValue())).toList();
				repository.saveVideos(videos);
				videos.forEach(v -> knownTypes.put(v.youtubeId(), v.type()));
			});
		}
		for (Program program : repository.programs()) {
			failed += attempt(program.name(), () -> {
				List<Video> videos = read(program.playlistId());
				repository.saveVideos(videos.stream().filter(v -> !knownTypes.containsKey(v.youtubeId())).toList());
				repository.addProgramVideos(program.playlistId(), videos.stream().map(Video::youtubeId).toList());
			});
		}
		if (properties.hasApiKey()) {
			failed += attempt("채널 통계", () -> {
				ApiPlaylistReader.ChannelStats stats = api.channelStats(properties.channelId());
				repository.saveChannelStats(shorten(stats.subscribers()), "%,d".formatted(stats.videos()),
						LocalDate.now(ZoneId.of("Asia/Seoul")));
			});
		}
		log.info("유튜브 갱신 완료: 방식={}, 유형별 목록 영상 {}개, 실패 {}건", properties.hasApiKey() ? "Data API" : "RSS",
				knownTypes.size(), failed);
	}

	/** 키가 있으면 API를 쓰고, API가 실패하면(한도 초과 등) RSS로 대신한다. */
	private List<Video> read(String playlistId) {
		if (properties.hasApiKey()) {
			try {
				return api.read(playlistId);
			}
			catch (RuntimeException ex) {
				log.warn("Data API 실패, RSS로 대신합니다: {} ({})", playlistId, ex.getMessage());
			}
		}
		return rss.read(playlistId);
	}

	private static int attempt(String name, Runnable task) {
		try {
			task.run();
			return 0;
		}
		catch (RuntimeException ex) {
			log.warn("유튜브 갱신 실패: {} ({})", name, ex.getMessage());
			return 1;
		}
	}

	/** 1440000 → 144만 */
	static String shorten(long count) {
		return count >= 10_000 ? "%,d만".formatted(count / 10_000) : "%,d".formatted(count);
	}
}
