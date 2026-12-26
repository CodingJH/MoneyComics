package com.moneycomics.content;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** 사이트 콘텐츠 저장소. 기본(oracle 프로필)은 MyBatis, json 프로필은 메모리 구현을 쓴다. */
public interface ContentRepository {

	Channel channel();

	List<Program> programs();

	VideoPage videos(VideoQuery query);

	Optional<Video> video(String youtubeId);

	/** 함께 볼 영상. 같은 프로그램의 영상이 먼저 나오고, 쇼츠는 쇼츠끼리 묶는다. */
	List<Video> related(String youtubeId, int limit);

	/** 없는 영상은 추가하고 있는 영상은 새 값으로 바꾼다. 길이를 모르면(null) 기존 길이를 유지한다. */
	void saveVideos(List<Video> videos);

	/** 프로그램에 속한 영상을 추가한다. */
	void addProgramVideos(String playlistId, List<String> youtubeIds);

	void saveChannelStats(String subscribers, String videoCount, LocalDate asOf);
}
