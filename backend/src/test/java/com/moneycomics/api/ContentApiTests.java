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
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("json")
class ContentApiTests {

	@Autowired
	MockMvc mvc;

	@Test
	void channel() throws Exception {
		mvc.perform(get("/api/channel")).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("머니코믹스"))
				.andExpect(jsonPath("$.since").value("2021-09-16"));
	}

	@Test
	void programs() throws Exception {
		mvc.perform(get("/api/programs")).andExpect(status().isOk())
				.andExpect(jsonPath("$", not(empty())));
	}

	@Test
	void videosAreNewestFirst() throws Exception {
		mvc.perform(get("/api/videos")).andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(15)))
				.andExpect(jsonPath("$[0].youtubeId").value("qkhqxY8GHXA"))
				.andExpect(jsonPath("$[0].publishedAt").value("2026-12-26T09:00:04Z"));
	}

	@Test
	void videosFilterByKeywordAndType() throws Exception {
		mvc.perform(get("/api/videos").param("q", " 청약 "))
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].title", containsString("청약")));
		mvc.perform(get("/api/videos").param("type", "LIVE"))
				.andExpect(jsonPath("$", hasSize(3)))
				.andExpect(jsonPath("$[*].type", everyItem(is("LIVE"))));
		mvc.perform(get("/api/videos").param("type", "SHORTS"))
				.andExpect(jsonPath("$", hasSize(7)));
	}

	@Test
	void unknownVideoTypeIsBadRequest() throws Exception {
		mvc.perform(get("/api/videos").param("type", "NOPE")).andExpect(status().isBadRequest());
	}
}
