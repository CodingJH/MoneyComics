package com.moneycomics.content;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** schema.sql이 설정한 구분 기호로 올바르게 나뉘는지 DB 없이 확인한다. */
class SchemaScriptTests {

	@Test
	void splitsIntoCompleteStatements() throws Exception {
		Properties properties = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application-oracle.properties"));
		ResourceDatabasePopulator populator = new ResourceDatabasePopulator(new ClassPathResource("db/schema.sql"));
		populator.setSeparator(properties.getProperty("spring.sql.init.separator"));
		populator.setSqlScriptEncoding("UTF-8");
		Connection connection = mock(Connection.class);
		Statement statement = mock(Statement.class);
		when(connection.createStatement()).thenReturn(statement);
		when(statement.getUpdateCount()).thenReturn(-1);

		populator.populate(connection);

		ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
		verify(statement, atLeastOnce()).execute(sql.capture());
		List<String> statements = sql.getAllValues();
		assertThat(statements).hasSize(7).allMatch(s -> s.startsWith("CREATE ") || s.startsWith("BEGIN "));
		assertThat(statements).filteredOn(s -> s.startsWith("BEGIN ")).singleElement().asString().endsWith("END;");
	}
}
