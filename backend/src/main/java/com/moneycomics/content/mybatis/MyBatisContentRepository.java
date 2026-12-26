package com.moneycomics.content.mybatis;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.moneycomics.content.Channel;
import com.moneycomics.content.ContentRepository;
import com.moneycomics.content.Program;
import com.moneycomics.content.Video;
import com.moneycomics.content.VideoPage;
import com.moneycomics.content.VideoQuery;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Primary
@Profile("oracle")
class MyBatisContentRepository implements ContentRepository {

	private final ContentMapper mapper;

	MyBatisContentRepository(ContentMapper mapper) {
		this.mapper = mapper;
	}

	@Override
	public Channel channel() {
		return mapper.findChannel();
	}

	@Override
	public List<Program> programs() {
		return mapper.findPrograms();
	}

	@Override
	public VideoPage videos(VideoQuery query) {
		return new VideoPage(mapper.findVideos(query, query.offset()), mapper.countVideos(query), query.page(), query.size());
	}

	@Override
	public Optional<Video> video(String youtubeId) {
		return Optional.ofNullable(mapper.findVideo(youtubeId));
	}

	@Override
	public List<Video> related(String youtubeId, int limit) {
		return mapper.findRelated(youtubeId, limit);
	}

	@Override
	@Transactional
	public void saveVideos(List<Video> videos) {
		for (Video video : videos) {
			if (mapper.updateVideo(video) == 0) {
				mapper.insertVideo(video);
			}
		}
	}

	@Override
	@Transactional
	public void addProgramVideos(String playlistId, List<String> youtubeIds) {
		youtubeIds.forEach(id -> mapper.mergeProgramVideo(playlistId, id));
	}

	@Override
	public void saveChannelStats(String subscribers, String videoCount, LocalDate asOf) {
		mapper.updateChannelStats(subscribers, videoCount, asOf);
	}
}
