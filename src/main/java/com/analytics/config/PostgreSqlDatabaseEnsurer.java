package com.analytics.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;

/**
 * Connects to the PostgreSQL maintenance database and creates {@code analytics.database.name} if it
 * does not exist, so the app can start when the target DB has not been created yet.
 */
public final class PostgreSqlDatabaseEnsurer implements ApplicationListener<ApplicationEnvironmentPreparedEvent>, Ordered {

	private static final Logger log = LoggerFactory.getLogger(PostgreSqlDatabaseEnsurer.class);

	@Override
	public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
		Environment env = event.getEnvironment();
		if (!env.getProperty("analytics.database.create-if-not-exists", Boolean.class, true)) {
			return;
		}
		String jdbcUrl = env.getProperty("spring.datasource.url", "");
		if (!jdbcUrl.startsWith("jdbc:postgresql:")) {
			return;
		}

		String host = env.getProperty("analytics.database.host", "localhost");
		int port = env.getProperty("analytics.database.port", Integer.class, 5432);
		String dbName = env.getProperty("analytics.database.name", "analytics");
		String adminDb = env.getProperty("analytics.database.admin-database", "postgres");
		String user = env.getProperty("analytics.database.username", "postgres");
		String password = env.getProperty("analytics.database.password", "postgres");

		if (!isSimpleIdentifier(dbName) || !isSimpleIdentifier(adminDb)) {
			throw new IllegalArgumentException(
					"analytics.database.name and analytics.database.admin-database must match [a-zA-Z0-9_]+");
		}

		String adminUrl = "jdbc:postgresql://" + host + ":" + port + "/" + adminDb;
		try (Connection connection = DriverManager.getConnection(adminUrl, user, password)) {
			connection.setAutoCommit(true);
			if (databaseExists(connection, dbName)) {
				return;
			}
			log.info("Creating PostgreSQL database '{}'", dbName);
			try (Statement st = connection.createStatement()) {
				st.executeUpdate("CREATE DATABASE " + dbName);
			}
		} catch (SQLException e) {
			throw new IllegalStateException(
					"Could not ensure PostgreSQL database '" + dbName + "' exists (connected via '" + adminDb + "'). "
							+ "Create it manually or fix credentials / admin-database.",
					e);
		}
	}

	private static boolean databaseExists(Connection connection, String dbName) throws SQLException {
		String sql = "SELECT 1 FROM pg_database WHERE datname = ?";
		try (PreparedStatement ps = connection.prepareStatement(sql)) {
			ps.setString(1, dbName);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next();
			}
		}
	}

	/** Unquoted PostgreSQL identifiers only (avoids SQL injection in CREATE DATABASE). */
	private static boolean isSimpleIdentifier(String name) {
		return name != null && !name.isEmpty() && name.length() <= 63 && name.matches("[a-zA-Z_][a-zA-Z0-9_]*");
	}

	@Override
	public int getOrder() {
		return Ordered.HIGHEST_PRECEDENCE + 10;
	}
}
