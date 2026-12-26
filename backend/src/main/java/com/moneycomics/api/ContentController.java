package com.moneycomics.api;

import java.util.List;

import com.moneycomics.content.Channel;
import com.moneycomics.content.ContentRepository;
import com.moneycomics.content.Program;
import com.moneycomics.content.Video;
import com.moneycomics.content.VideoPage;
import com.moneycomics.content.VideoQuery;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class ContentController {

	private static final int RELATED_LIMIT = 12;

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

	@GetMapping("/videos")
	VideoPage videos(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Video.Type type,
			@RequestParam(defaultValue = "") String program, @RequestParam(defaultValue = "LATEST") VideoQuery.Sort sort,
			@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "24") int size) {
		return repository.videos(new VideoQuery(q, type, program, sort, page, size));
	}

	@GetMapping("/videos/{id}")
	Video video(@PathVariable String id) {
		return repository.video(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	@GetMapping("/videos/{id}/related")
	List<Video> related(@PathVariable String id) {
		return repository.related(id, RELATED_LIMIT);
	}
}
