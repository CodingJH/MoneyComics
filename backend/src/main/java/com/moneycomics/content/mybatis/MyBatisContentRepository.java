package com.moneycomics.content.mybatis;

import java.util.List;

import com.moneycomics.content.Channel;
import com.moneycomics.content.ContentRepository;
import com.moneycomics.content.Program;
import com.moneycomics.content.Video;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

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
	public List<Video> videos(String q, Video.Type type) {
		return mapper.findVideos(q, type);
	}
}
