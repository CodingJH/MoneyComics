package com.moneycomics.content;

import java.time.Instant;

public record Video(String youtubeId, String title, Instant publishedAt, long views, Type type) {

	public enum Type {
		VIDEO, SHORTS, LIVE
	}
}
