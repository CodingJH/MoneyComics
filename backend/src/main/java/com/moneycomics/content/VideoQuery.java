package com.moneycomics.content;

/**
 * 영상 목록 조건.
 * @param q 제목 검색어. 비어 있으면 전체
 * @param type 영상 유형. null이면 전체
 * @param program 재생목록 ID. 비어 있으면 전체
 * @param page 1부터 시작
 */
public record VideoQuery(String q, Video.Type type, String program, Sort sort, int page, int size) {

	public static final int MAX_SIZE = 48;

	public enum Sort {
		LATEST, POPULAR
	}

	public VideoQuery {
		q = q == null ? "" : q.strip();
		program = program == null ? "" : program.strip();
		sort = sort == null ? Sort.LATEST : sort;
		page = Math.clamp(page, 1, 100_000);
		size = Math.clamp(size, 1, MAX_SIZE);
	}

	public int offset() {
		return (page - 1) * size;
	}
}
