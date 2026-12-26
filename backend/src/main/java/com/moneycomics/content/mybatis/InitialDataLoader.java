package com.moneycomics.content.mybatis;

import java.util.List;

import com.moneycomics.content.InMemoryContentRepository;
import com.moneycomics.content.Program;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 처음 연결한 빈 DB에 data/content.json 내용을 넣는다. 이미 데이터가 있으면 건드리지 않는다. */
@Component
@Profile("oracle")
class InitialDataLoader implements ApplicationRunner {

	private final ContentMapper mapper;

	private final InMemoryContentRepository initial;

	InitialDataLoader(ContentMapper mapper, InMemoryContentRepository initial) {
		this.mapper = mapper;
		this.initial = initial;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		if (mapper.countChannels() > 0) {
			return;
		}
		mapper.insertChannel(initial.channel());
		List<Program> programs = initial.programs();
		for (int i = 0; i < programs.size(); i++) {
			mapper.insertProgram(programs.get(i), i + 1);
		}
		initial.allVideos().forEach(mapper::insertVideo);
	}
}
