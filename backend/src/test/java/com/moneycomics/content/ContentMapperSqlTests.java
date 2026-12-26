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
		assertThat(sql("", null, "", null)).doesNotContain("WHERE")
				.endsWith("FROM VIDEO V ORDER BY V.PUBLISHED_AT DESC, V.YOUTUBE_ID OFFSET ? ROWS FETCH NEXT ? ROWS ONLY");
	}

	@Test
	void eachFilterAddsItsCondition() {
		assertThat(sql("청약", null, "", null)).contains("WHERE INSTR(LOWER(V.TITLE), LOWER(?)) > 0 ORDER BY");
		assertThat(sql("", Video.Type.LIVE, "", null)).contains("WHERE V.VIDEO_TYPE = ? ORDER BY");
		assertThat(sql("청약", Video.Type.LIVE, "PL1", null)).contains("> 0 AND V.VIDEO_TYPE = ? AND EXISTS (");
	}

	@Test
	void popularSortsByViews() {
		assertThat(sql("", null, "", VideoQuery.Sort.POPULAR)).contains("ORDER BY V.VIEW_COUNT DESC");
	}

	private String sql(String q, Video.Type type, String program, VideoQuery.Sort sort) {
		Map<String, Object> params = new HashMap<>();
		params.put("query", new VideoQuery(q, type, program, sort, 1, 24));
		params.put("offset", 0);
		return configuration.getMappedStatement("com.moneycomics.content.mybatis.ContentMapper.findVideos")
				.getBoundSql(params).getSql().replaceAll("\\s+", " ").strip();
	}
}
