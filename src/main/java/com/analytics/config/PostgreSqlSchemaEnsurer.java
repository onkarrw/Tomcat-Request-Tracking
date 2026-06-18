package com.analytics.config;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Applies reference DDL from {@code classpath:queries.sql} at startup.
 * Statements use {@code IF NOT EXISTS}, so existing tables/indexes are left alone.
 * Hibernate {@code ddl-auto=update} can still align columns with JPA entities afterward.
 */
@Slf4j
@Component("postgresqlSchemaEnsurer")
@Order(0)
@ConditionalOnProperty(prefix = "analytics.database", name = "apply-schema-if-missing", havingValue = "true", matchIfMissing = true)
public class PostgreSqlSchemaEnsurer {

	private final DataSource dataSource;
	private final ResourceLoader resourceLoader;
	private final String schemaLocation;

	public PostgreSqlSchemaEnsurer(
			DataSource dataSource,
			ResourceLoader resourceLoader,
			@Value("${analytics.database.schema-location:classpath:queries.sql}") String schemaLocation) {
		this.dataSource = dataSource;
		this.resourceLoader = resourceLoader;
		this.schemaLocation = schemaLocation;
		applySchema();
	}

	private void applySchema() {
		Resource resource = resourceLoader.getResource(schemaLocation);
		if (!resource.exists()) {
			log.warn("Schema resource {} not found; skipping DDL apply", schemaLocation);
			return;
		}

		List<String> statements;
		try {
			statements = parseExecutableStatements(resource);
		} catch (Exception e) {
			throw new IllegalStateException("Failed to read schema from " + schemaLocation, e);
		}

		if (statements.isEmpty()) {
			log.warn("No executable DDL found in {}", schemaLocation);
			return;
		}

		try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
			for (String sql : statements) {
				statement.execute(sql);
			}
			log.info("PostgreSQL schema ensured from {} ({} statement(s), IF NOT EXISTS)", schemaLocation, statements.size());
		} catch (SQLException e) {
			throw new IllegalStateException("Failed applying schema from " + schemaLocation, e);
		}
	}

	static List<String> parseExecutableStatements(Resource resource) throws Exception {
		StringBuilder file = new StringBuilder();
		try (BufferedReader reader =
				new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null) {
				String trimmed = line.trim();
				if (trimmed.startsWith("--")) {
					continue;
				}
				file.append(line).append('\n');
			}
		}

		List<String> statements = new ArrayList<>();
		for (String raw : file.toString().split(";")) {
			String sql = raw.trim();
			if (sql.isEmpty()) {
				continue;
			}
			String upper = sql.toUpperCase();
			if (upper.startsWith("CREATE TABLE") || upper.startsWith("CREATE INDEX")) {
				statements.add(sql);
			}
		}
		return statements;
	}
}
