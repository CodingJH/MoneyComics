package com.moneycomics.youtube;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.moneycomics.content.Video;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.JsonNode;

/** YouTube Data API v3. 재생목록 전체와 영상 길이, 구독자 수를 준다. 50개를 읽을 때마다 하루 한도를 2단위 쓴다. */
@Component
class ApiPlaylistReader implements PlaylistReader {

	record ChannelStats(long subscribers, long videos) {
	}

	private static final String BASE = "https://www.googleapis.com/youtube/v3";

	/** 쇼츠의 최대 길이. API에는 쇼츠 표시가 없어 추정에 쓴다. */
	private static final int SHORTS_MAX_SEC = 180;

	private final RestClient http;

	private final String apiKey;

	ApiPlaylistReader(RestClient youtubeHttp, YouTubeProperties properties) {
		this.http = youtubeHttp;
		this.apiKey = properties.apiKey();
	}

	@Override
	public List<Video> read(String playlistId) {
		List<Video> videos = new ArrayList<>();
		String pageToken = "";
		do {
			JsonNode page = get("/playlistItems?part=contentDetails&maxResults=50&playlistId={id}&pageToken={token}",
					playlistId, pageToken);
			List<String> ids = new ArrayList<>();
			page.path("items").forEach(item -> ids.add(item.path("contentDetails").path("videoId").asString()));
			if (!ids.isEmpty()) {
				get("/videos?part=snippet,contentDetails,statistics,liveStreamingDetails&maxResults=50&id={ids}",
						String.join(",", ids)).path("items").forEach(item -> videos.add(toVideo(item)));
			}
			pageToken = page.path("nextPageToken").asString("");
		}
		while (!pageToken.isEmpty());
		return videos;
	}

	ChannelStats channelStats(String channelId) {
		JsonNode stats = get("/channels?part=statistics&id={id}", channelId).path("items").path(0).path("statistics");
		if (stats.isMissingNode()) {
			throw new IllegalStateException("채널 통계가 없습니다");
		}
		return new ChannelStats(stats.path("subscriberCount").asLong(), stats.path("videoCount").asLong());
	}

	/** 키는 주소가 아니라 헤더로 보내 로그에 남지 않게 한다. */
	private JsonNode get(String path, Object... variables) {
		return http.get().uri(BASE + path, variables).header("X-goog-api-key", apiKey).retrieve().body(JsonNode.class);
	}

	private static Video toVideo(JsonNode item) {
		JsonNode snippet = item.path("snippet");
		String title = snippet.path("title").asString();
		int seconds = (int) Duration.parse(item.path("contentDetails").path("duration").asString("PT0S")).toSeconds();
		Video.Type type = item.has("liveStreamingDetails") || PlaylistReader.hasLiveMark(title) ? Video.Type.LIVE
				: seconds > 0 && seconds <= SHORTS_MAX_SEC ? Video.Type.SHORTS : Video.Type.VIDEO;
		return new Video(item.path("id").asString(), PlaylistReader.cleanTitle(title),
				snippet.path("description").asString(""), Instant.parse(snippet.path("publishedAt").asString()),
				item.path("statistics").path("viewCount").asLong(0), seconds == 0 ? null : seconds, type);
	}
}
