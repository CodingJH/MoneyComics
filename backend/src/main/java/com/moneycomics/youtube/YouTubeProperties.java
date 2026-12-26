package com.moneycomics.youtube;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("youtube")
record YouTubeProperties(String channelId, String apiKey, boolean syncEnabled) {

	boolean hasApiKey() {
		return apiKey != null && !apiKey.isBlank();
	}

	/** 유튜브가 채널마다 만들어 두는 자동 재생목록 ID. 채널 ID의 앞 두 글자(UC)를 접두사로 바꾼 값이다. */
	String autoPlaylist(String prefix) {
		return prefix + channelId.substring(2);
	}
}
