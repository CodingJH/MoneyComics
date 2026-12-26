package com.moneycomics.youtube;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import com.moneycomics.content.Video;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/** 공개 RSS. 키가 필요 없는 대신 재생목록마다 15개까지만 주고 영상 길이는 없다. */
@Component
class RssPlaylistReader implements PlaylistReader {

	private static final String YT = "http://www.youtube.com/xml/schemas/2015";

	private static final String MEDIA = "http://search.yahoo.com/mrss/";

	private static final String ATOM = "http://www.w3.org/2005/Atom";

	private final RestClient http;

	RssPlaylistReader(RestClient youtubeHttp) {
		this.http = youtubeHttp;
	}

	@Override
	public List<Video> read(String playlistId) {
		byte[] xml = http.get().uri("https://www.youtube.com/feeds/videos.xml?playlist_id={id}", playlistId)
				.retrieve().body(byte[].class);
		return parse(new String(xml, StandardCharsets.UTF_8));
	}

	static List<Video> parse(String xml) {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			NodeList entries = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)))
					.getElementsByTagNameNS(ATOM, "entry");
			List<Video> videos = new ArrayList<>();
			for (int i = 0; i < entries.getLength(); i++) {
				videos.add(toVideo((Element) entries.item(i)));
			}
			return videos;
		}
		catch (Exception ex) {
			throw new IllegalStateException("유튜브 RSS를 해석하지 못했습니다", ex);
		}
	}

	private static Video toVideo(Element entry) {
		String title = first(entry, ATOM, "title").getTextContent();
		boolean shorts = first(entry, ATOM, "link").getAttribute("href").contains("/shorts/");
		Video.Type type = shorts ? Video.Type.SHORTS
				: PlaylistReader.hasLiveMark(title) ? Video.Type.LIVE : Video.Type.VIDEO;
		return new Video(first(entry, YT, "videoId").getTextContent(), PlaylistReader.cleanTitle(title),
				first(entry, MEDIA, "description").getTextContent(),
				OffsetDateTime.parse(first(entry, ATOM, "published").getTextContent()).toInstant(),
				Long.parseLong(first(entry, MEDIA, "statistics").getAttribute("views")), null, type);
	}

	private static Element first(Element parent, String namespace, String name) {
		Element found = (Element) parent.getElementsByTagNameNS(namespace, name).item(0);
		if (found == null) {
			throw new IllegalStateException("RSS에 " + name + " 항목이 없습니다");
		}
		return found;
	}
}
