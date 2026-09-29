package com.research.experimentplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import jakarta.persistence.Entity;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.flywaydb.core.Flyway;
import org.hibernate.SessionFactory;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.tool.schema.spi.SchemaFilter;
import org.hibernate.tool.schema.spi.SchemaFilterProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Ejercita las migraciones de Flyway (V2..V21) contra un Postgres 16 real, en lugar de que la
 * suite las ignore por completo (los tests normales arrancan con H2 + ddl-auto=create-drop +
 * flyway.enabled=false — ver ExperimentplatformApplicationTests).
 *
 * Reproduce el mismo arranque que produccion: las tablas mas sensibles (users, experiments,
 * participants, responses, phases, questions, groups, invitations, enrollments...) no vienen de
 * ningun fichero de migracion porque son anteriores a la adopcion de Flyway — las creo Hibernate
 * con ddl-auto y quedaron cubiertas por baseline-version=1 (ver
 * V21__enable_row_level_security.sql y TECH_DEBT.md). El resto de tablas SI las crean las
 * migraciones, y generarlas tambien desde la entidad rompe migraciones que las alteran despues
 * (p.ej. V9 renombra columnas que V8 creo en factorial_cell_levels).
 *
 * Por eso la fase 1 solo genera, desde las entidades JPA, las tablas cuyo nombre no aparece en
 * ningun "create table" de db/migration — el baseline real. La fase 2 aplica V2..V21 igual que en
 * produccion. La fase 3 reconstruye el modelo completo con hbm2ddl.auto=validate contra el
 * esquema ya migrado: si una entidad y su migracion divergen, Hibernate lanza
 * SchemaManagementException y el test falla, en vez de que solo se entere produccion con un
 * "column does not exist".
 */
@Testcontainers
class FlywayMigrationIntegrationTest {

	private static final String[] ENTITY_PACKAGES = {
		"com.research.experimentplatform.model",
		"com.research.experimentplatform.mcp.auth.entity"
	};

	private static final Pattern CREATE_TABLE_PATTERN =
		Pattern.compile("create\\s+table\\s+(if\\s+not\\s+exists\\s+)?([a-zA-Z_]+)", Pattern.CASE_INSENSITIVE);

	// "alter table X add column Y" SIN "if not exists": la migracion asume que la columna no
	// existe todavia. En una tabla baseline (creada por Hibernate desde la entidad ACTUAL, que ya
	// incluye esa columna porque es el estado final), hay que tirarla antes de aplicar la
	// migracion o el ADD COLUMN falla con "already exists" — exactamente lo que haria produccion
	// si alguien reejecutase Flyway desde cero sin la salvaguarda de baseline-version.
	private static final Pattern ADD_COLUMN_PATTERN = Pattern.compile(
		"alter\\s+table\\s+([a-zA-Z_]+)\\s+add\\s+column\\s+(if\\s+not\\s+exists\\s+)?([a-zA-Z_]+)",
		Pattern.CASE_INSENSITIVE);

	@Container
	static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

	@Test
	void baselineSchemaThenMigrationsMatchEntities() throws IOException {
		Set<Class<?>> allEntities = scanEntityClasses();
		Set<String> tablesCreatedByMigrations = tablesCreatedByMigrations();

		// Fase 1: esquema "pre-Flyway" generado desde TODAS las entidades JPA (para que Hibernate
		// pueda resolver las asociaciones entre ellas), pero solo se crean fisicamente las tablas
		// que ninguna migracion cubre — el baseline real (equivalente a lo que
		// hibernate.ddl-auto=update dejo en produccion antes de introducir Flyway).
		assertThatCode(() -> buildSessionFactory("create", allEntities, tablesCreatedByMigrations).close())
			.doesNotThrowAnyException();

		// Las migraciones de tablas baseline que agregan columnas sin "if not exists" (V13 sobre
		// experiments) asumen que esas columnas todavia no existen. El baseline recien creado ya
		// las tiene porque viene de la entidad actual, asi que se retiran antes de migrar.
		dropColumnsAddedLaterByMigrations(tablesCreatedByMigrations);

		// Fase 2: aplica V2..V21 exactamente como en produccion (baseline-on-migrate=true,
		// baseline-version=1: Flyway encuentra tablas ya creadas, las marca como version 1 y
		// aplica el resto en orden).
		Flyway flyway = Flyway.configure()
			.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
			.baselineOnMigrate(true)
			.baselineVersion("1")
			.locations("classpath:db/migration")
			.load();
		assertThatCode(flyway::migrate).doesNotThrowAnyException();

		// Ninguna tabla de "public" puede quedar sin RLS: Supabase las expone en su API REST con
		// la clave publica "anon" (ver V21 y el callback afterMigrate.sql).
		assertThat(tablesWithoutRowLevelSecurity()).isEmpty();

		// Fase 3: valida que TODAS las entidades JPA coinciden con el esquema resultante
		// (equivalente a arrancar la app con spring.jpa.hibernate.ddl-auto=validate).
		assertThatCode(() -> buildSessionFactory("validate", allEntities, null).close()).doesNotThrowAnyException();
	}

	private Set<String> tablesCreatedByMigrations() throws IOException {
		Set<String> tables = new HashSet<>();
		PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
		for (Resource resource : resolver.getResources("classpath:db/migration/V*.sql")) {
			String sql = new String(resource.getContentAsByteArray(), StandardCharsets.UTF_8);
			Matcher matcher = CREATE_TABLE_PATTERN.matcher(sql);
			while (matcher.find()) {
				tables.add(matcher.group(2).toLowerCase());
			}
		}
		return tables;
	}

	private List<String> tablesWithoutRowLevelSecurity() {
		List<String> tables = new ArrayList<>();
		try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
				Statement statement = connection.createStatement();
				ResultSet resultSet = statement.executeQuery(
					"select tablename from pg_tables where schemaname = 'public' and not rowsecurity")) {
			while (resultSet.next()) {
				tables.add(resultSet.getString(1));
			}
		} catch (java.sql.SQLException e) {
			throw new IllegalStateException("No se pudo consultar el estado de RLS", e);
		}
		return tables;
	}

	private void dropColumnsAddedLaterByMigrations(Set<String> tablesCreatedByMigrations) throws IOException {
		List<String[]> baselineTableColumnPairs = new ArrayList<>();
		PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
		for (Resource resource : resolver.getResources("classpath:db/migration/V*.sql")) {
			String sql = new String(resource.getContentAsByteArray(), StandardCharsets.UTF_8);
			Matcher matcher = ADD_COLUMN_PATTERN.matcher(sql);
			while (matcher.find()) {
				String table = matcher.group(1).toLowerCase();
				boolean alreadyGuarded = matcher.group(2) != null;
				String column = matcher.group(3).toLowerCase();
				if (!alreadyGuarded && !tablesCreatedByMigrations.contains(table)) {
					baselineTableColumnPairs.add(new String[] { table, column });
				}
			}
		}
		if (baselineTableColumnPairs.isEmpty()) {
			return;
		}
		try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
				Statement statement = connection.createStatement()) {
			for (String[] pair : baselineTableColumnPairs) {
				statement.execute("alter table " + pair[0] + " drop column if exists " + pair[1]);
			}
		} catch (java.sql.SQLException e) {
			throw new IllegalStateException("No se pudieron revertir columnas del baseline antes de migrar", e);
		}
	}

	private SessionFactory buildSessionFactory(String hbm2ddlAuto, Set<Class<?>> entityClasses, Set<String> tablesCreatedByMigrations) {
		StandardServiceRegistryBuilder registryBuilder = new StandardServiceRegistryBuilder()
			.applySetting("hibernate.connection.url", postgres.getJdbcUrl())
			.applySetting("hibernate.connection.username", postgres.getUsername())
			.applySetting("hibernate.connection.password", postgres.getPassword())
			.applySetting("hibernate.connection.driver_class", "org.postgresql.Driver")
			.applySetting("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect")
			.applySetting("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
			.applySetting("hibernate.hbm2ddl.auto", hbm2ddlAuto);
		if (tablesCreatedByMigrations != null) {
			registryBuilder.applySetting("hibernate.hbm2ddl.schema_filter_provider", baselineOnlyFilterProvider(tablesCreatedByMigrations));
		}
		StandardServiceRegistry registry = registryBuilder.build();
		try {
			MetadataSources sources = new MetadataSources(registry);
			entityClasses.forEach(sources::addAnnotatedClass);
			Metadata metadata = sources.buildMetadata();
			return metadata.buildSessionFactory();
		} catch (RuntimeException e) {
			StandardServiceRegistryBuilder.destroy(registry);
			throw e;
		}
	}

	private SchemaFilterProvider baselineOnlyFilterProvider(Set<String> tablesCreatedByMigrations) {
		SchemaFilter baselineOnly = new SchemaFilter() {
			@Override
			public boolean includeNamespace(org.hibernate.boot.model.relational.Namespace namespace) {
				return true;
			}

			@Override
			public boolean includeTable(org.hibernate.mapping.Table table) {
				return !tablesCreatedByMigrations.contains(table.getName().toLowerCase());
			}

			@Override
			public boolean includeSequence(org.hibernate.boot.model.relational.Sequence sequence) {
				return true;
			}
		};
		return new SchemaFilterProvider() {
			@Override
			public SchemaFilter getCreateFilter() {
				return baselineOnly;
			}

			@Override
			public SchemaFilter getDropFilter() {
				return SchemaFilter.ALL;
			}

			@Override
			public SchemaFilter getTruncatorFilter() {
				return SchemaFilter.ALL;
			}

			@Override
			public SchemaFilter getMigrateFilter() {
				return baselineOnly;
			}

			@Override
			public SchemaFilter getValidateFilter() {
				return SchemaFilter.ALL;
			}
		};
	}

	private Set<Class<?>> scanEntityClasses() {
		ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
		scanner.addIncludeFilter(new AnnotationTypeFilter(Entity.class));

		Set<Class<?>> entityClasses = new HashSet<>();
		for (String basePackage : ENTITY_PACKAGES) {
			for (BeanDefinition candidate : scanner.findCandidateComponents(basePackage)) {
				try {
					entityClasses.add(Class.forName(candidate.getBeanClassName()));
				} catch (ClassNotFoundException e) {
					throw new IllegalStateException("No se pudo cargar la entidad " + candidate.getBeanClassName(), e);
				}
			}
		}
		return entityClasses;
	}
}
