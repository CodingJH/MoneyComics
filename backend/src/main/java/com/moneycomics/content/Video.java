package com.moneycomics.content;

import java.time.Instant;

/** durationSec은 모르면 null, description은 목록 조회에서 null이다. */
public record Video(String youtubeId, String title, String description, Instant publishedAt, long views,
		Integer durationSec, Type type) {

	public enum Type {
		VIDEO, SHORTS, LIVE
	}

	public Video withType(Type newType) {
		return new Video(youtubeId, title, description, publishedAt, views, durationSec, newType);
	}

	public Video withoutDescription() {
		return new Video(youtubeId, title, null, publishedAt, views, durationSec, type);
	}
}
