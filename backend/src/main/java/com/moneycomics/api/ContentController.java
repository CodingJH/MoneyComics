package com.moneycomics.api;

import java.util.List;

import com.moneycomics.content.Channel;
import com.moneycomics.content.ContentRepository;
import com.moneycomics.content.Program;
import com.moneycomics.content.Video;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class ContentController {

	private final ContentRepository repository;

	ContentController(ContentRepository repository) {
		this.repository = repository;
	}

	@GetMapping("/channel")
	Channel channel() {
		return repository.channel();
	}

	@GetMapping("/programs")
	List<Program> programs() {
		return repository.programs();
	}

	/**
	 * @param q 제목 검색어
	 * @param type 영상 유형. 없으면 전체
	 */
	@GetMapping("/videos")
	List<Video> videos(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Video.Type type) {
		return repository.videos(q.strip(), type);
	}
}
