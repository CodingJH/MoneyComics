package com.moneycomics.content;

/** 채널의 고정 코너(유튜브 재생목록). coverVideoId는 가장 최근 영상이며, 영상이 없으면 null이다. */
public record Program(String playlistId, String name, String description, String coverVideoId) {
}
