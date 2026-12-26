package com.moneycomics.content;

import java.time.LocalDate;

/** 채널 소개 정보. 구독자·영상 수는 asOf 날짜에 유튜브에 표시된 값이다. */
public record Channel(String name, String tagline, String url, String contactEmail,
		String subscribers, String videoCount, LocalDate since, LocalDate asOf) {
}
