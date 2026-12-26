package com.moneycomics.youtube;

import java.util.List;

import com.moneycomics.content.Video;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** 네트워크 없이 유튜브 응답 해석을 확인한다. */
class YouTubeReaderTests {

	@Test
	void readsRss() {
		List<Video> videos = RssPlaylistReader.parse("""
				<feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/" xmlns="http://www.w3.org/2005/Atom">
				 <title>채널</title>
				 <entry><yt:videoId>a1</yt:videoId><title>🔴 LIVE [시황] A &amp; B</title>
				  <link rel="alternate" href="https://www.youtube.com/watch?v=a1"/><published>2026-12-24T06:39:09+00:00</published>
				  <media:group><media:description>설명</media:description><media:community><media:statistics views="12"/></media:community></media:group></entry>
				 <entry><yt:videoId>b2</yt:videoId><title>쇼츠</title>
				  <link rel="alternate" href="https://www.youtube.com/shorts/b2"/><published>2026-12-24T06:39:09+00:00</published>
				  <media:group><media:description/><media:community><media:statistics views="3"/></media:community></media:group></entry>
				</feed>""");
		assertThat(videos).extracting(Video::title).containsExactly("[시황] A & B", "쇼츠");
		assertThat(videos).extracting(Video::type).containsExactly(Video.Type.LIVE, Video.Type.SHORTS);
		assertThat(videos.getFirst().views()).isEqualTo(12);
	}

	@Test
	void readsEveryApiPageAndKeepsKeyOutOfUrl() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		ApiPlaylistReader reader = new ApiPlaylistReader(builder.build(), new YouTubeProperties("UCx", "test-key", true));
		expect(server, "/playlistItems", "{\"nextPageToken\":\"T2\",\"items\":[{\"contentDetails\":{\"videoId\":\"a1\"}}]}");
		expect(server, "/videos", video("a1", "PT1H2M3S"));
		expect(server, "pageToken=T2", "{\"items\":[{\"contentDetails\":{\"videoId\":\"b2\"}}]}");
		expect(server, "/videos", video("b2", "PT45S"));

		List<Video> videos = reader.read("PL1");

		server.verify();
		assertThat(videos).extracting(Video::youtubeId).containsExactly("a1", "b2");
		assertThat(videos).extracting(Video::durationSec).containsExactly(3723, 45);
		assertThat(videos).extracting(Video::type).containsExactly(Video.Type.VIDEO, Video.Type.SHORTS);
	}

	@Test
	void shortensCounts() {
		assertThat(YouTubeSync.shorten(1_440_000)).isEqualTo("144만");
		assertThat(YouTubeSync.shorten(9_999)).isEqualTo("9,999");
	}

	private static void expect(MockRestServiceServer server, String urlPart, String json) {
		server.expect(requestTo(containsString(urlPart))).andExpect(requestTo(not(containsString("test-key"))))
				.andExpect(header("X-goog-api-key", "test-key")).andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
	}

	private static String video(String id, String duration) {
		return """
				{"items":[{"id":"%s","snippet":{"title":"제목","description":"설명","publishedAt":"2026-12-24T06:39:09Z"},
				"contentDetails":{"duration":"%s"},"statistics":{"viewCount":"10"}}]}""".formatted(id, duration);
	}
}
