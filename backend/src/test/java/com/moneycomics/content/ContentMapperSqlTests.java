package com.moneycomics.content;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** DB 없이 매퍼 XML을 읽어 동적 SQL이 조건에 맞게 만들어지는지 확인한다. */
class ContentMapperSqlTests {

	private final Configuration configuration = new Configuration();

	@BeforeEach
	void loadMapper() throws Exception {
		String path = "mapper/ContentMapper.xml";
		try (InputStream in = Resources.getResourceAsStream(path)) {
			new XMLMapperBuilder(in, configuration, path, configuration.getSqlFragments()).parse();
		}
	}

	@Test
	void noFilterHasNoWhere() {
		assertThat(videoSql("", null)).doesNotContain("WHERE").endsWith("FROM VIDEO ORDER BY PUBLISHED_AT DESC, YOUTUBE_ID");
	}

	@Test
	void eachFilterAddsItsCondition() {
		assertThat(videoSql("청약", null)).contains("WHERE INSTR(LOWER(TITLE), LOWER(?)) > 0 ORDER BY");
		assertThat(videoSql("", Video.Type.LIVE)).contains("WHERE VIDEO_TYPE = ? ORDER BY");
		assertThat(videoSql("청약", Video.Type.LIVE)).contains("> 0 AND VIDEO_TYPE = ? ORDER BY");
	}

	private String videoSql(String q, Video.Type type) {
		Map<String, Object> params = new HashMap<>();
		params.put("q", q);
		params.put("type", type);
		return configuration.getMappedStatement("com.moneycomics.content.mybatis.ContentMapper.findVideos")
				.getBoundSql(params).getSql().replaceAll("\\s+", " ").strip();
	}
}
