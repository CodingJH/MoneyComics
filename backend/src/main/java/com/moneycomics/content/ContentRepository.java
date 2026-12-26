package com.moneycomics.content;

import java.util.List;

/** 사이트 콘텐츠 저장소. 기본(oracle 프로필)은 MyBatis, json 프로필은 JSON 구현을 쓴다. */
public interface ContentRepository {

	Channel channel();

	List<Program> programs();

	/**
	 * 최신순 영상 목록.
	 * @param q 제목 검색어. 비어 있으면 전체
	 * @param type 영상 유형. null이면 전체
	 */
	List<Video> videos(String q, Video.Type type);
}
