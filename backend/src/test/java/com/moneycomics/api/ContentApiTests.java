package com.moneycomics.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "youtube.sync-enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("json")
class ContentApiTests {

	@Autowired
	MockMvc mvc;

	@Test
	void channelAndPrograms() throws Exception {
		mvc.perform(get("/api/channel")).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("머니코믹스"))
				.andExpect(jsonPath("$.since").value("2021-09-16"));
		mvc.perform(get("/api/programs")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(6)));
	}

	@Test
	void videosAreNewestFirst() throws Exception {
		mvc.perform(get("/api/videos")).andExpect(status().isOk())
				.andExpect(jsonPath("$.total").value(15))
				.andExpect(jsonPath("$.items[0].youtubeId").value("qkhqxY8GHXA"))
				.andExpect(jsonPath("$.items[0].publishedAt").value("2026-12-26T09:00:04Z"));
	}

	@Test
	void videosCanBeSortedByViews() throws Exception {
		mvc.perform(get("/api/videos").param("sort", "POPULAR"))
				.andExpect(jsonPath("$.items[0].youtubeId").value("VsjTqfbL088"));
	}

	@Test
	void videosFilterByKeywordAndType() throws Exception {
		mvc.perform(get("/api/videos").param("q", " 청약 "))
				.andExpect(jsonPath("$.items", hasSize(1)))
				.andExpect(jsonPath("$.items[0].title", containsString("청약")));
		mvc.perform(get("/api/videos").param("type", "LIVE"))
				.andExpect(jsonPath("$.items", hasSize(3)))
				.andExpect(jsonPath("$.items[*].type", everyItem(is("LIVE"))));
	}

	@Test
	void videosArePaged() throws Exception {
		mvc.perform(get("/api/videos").param("page", "2").param("size", "10"))
				.andExpect(jsonPath("$.items", hasSize(5)))
				.andExpect(jsonPath("$.total").value(15));
		mvc.perform(get("/api/videos").param("page", "-1").param("size", "9999"))
				.andExpect(jsonPath("$.page").value(1))
				.andExpect(jsonPath("$.size").value(48));
	}

	@Test
	void videoAndRelated() throws Exception {
		mvc.perform(get("/api/videos/NZeiisiXLU4")).andExpect(status().isOk())
				.andExpect(jsonPath("$.type").value("SHORTS"));
		mvc.perform(get("/api/videos/NZeiisiXLU4/related"))
				.andExpect(jsonPath("$", hasSize(6)))
				.andExpect(jsonPath("$[*].type", everyItem(is("SHORTS"))))
				.andExpect(jsonPath("$[*].youtubeId", not(everyItem(is("NZeiisiXLU4")))));
	}

	@Test
	void badInputIsClientError() throws Exception {
		mvc.perform(get("/api/videos").param("type", "NOPE")).andExpect(status().isBadRequest());
		mvc.perform(get("/api/videos/unknown")).andExpect(status().isNotFound());
	}
}
