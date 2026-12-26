package com.moneycomics.youtube;

import java.util.List;

import com.moneycomics.content.Video;

/** 유튜브 재생목록의 영상을 읽는다. 유형은 추정값이므로 더 확실한 정보가 있으면 바꿔 쓴다. */
interface PlaylistReader {

	List<Video> read(String playlistId);

	/** 제목 앞의 "🔴 LIVE" 표시를 뗀다. 유형은 따로 보여 준다. */
	static String cleanTitle(String title) {
		return title.replaceFirst("^🔴\\s*LIVE\\s*", "").replaceAll("\\s+", " ").strip();
	}

	static boolean hasLiveMark(String title) {
		return title.matches("^🔴\\s*LIVE.*");
	}
}
