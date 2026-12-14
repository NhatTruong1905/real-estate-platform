package com.ndnt.tools.storage;

import com.ndnt.configs.StorageConfiguration;
import com.ndnt.services.interfaces.storage.ObjectStorage;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** Explicit, one-off tool. Never runs on application startup and never changes R2 objects. */
public final class PropertyImageBackfill {
    public static void main(String[] args) throws Exception {
        boolean apply = Arrays.asList(args).contains("--apply");
        String manifest = Arrays.stream(args).filter(arg -> arg.startsWith("--manifest="))
                .map(arg -> arg.substring("--manifest=".length())).findFirst()
                .orElse("target/property-images-" + System.currentTimeMillis() + ".properties");
        var environment = new StandardEnvironment();
        load(environment, "application.properties", false);
        load(environment, "application-secret.properties", true);
        try (var context = new AnnotationConfigApplicationContext()) {
            context.setEnvironment(environment);
            context.register(StorageConfiguration.class);
            context.refresh();
            ObjectStorage storage = context.getBean(ObjectStorage.class);
            try (Connection connection = DriverManager.getConnection(
                    environment.getRequiredProperty("spring.datasource.url"),
                    environment.getRequiredProperty("spring.datasource.username"),
                    environment.getRequiredProperty("spring.datasource.password"))) {
                String dialect = connection.getMetaData().getDatabaseProductName().toLowerCase(Locale.ROOT);
                if (!dialect.contains("mysql") && !dialect.contains("postgresql"))
                    throw new IllegalStateException("Only MySQL and PostgreSQL are supported");
                boolean exists = tableExists(connection);
                if (apply && !exists) {
                    ScriptUtils.executeSqlScript(connection, new FileSystemResource(
                            "db/migrations/005_property_image_" + (dialect.contains("mysql") ? "mysql" : "postgresql") + "_forward.sql"));
                    exists = true;
                }
                connection.setAutoCommit(false);
                try {
                    // Existing save/delete flows lock these same parent rows. Hold locks through listing + commit.
                    List<Integer> ids = new ArrayList<>();
                    try (var statement = connection.createStatement(); var rows = statement.executeQuery(
                            "select id from property order by id" + (apply ? " for update" : ""))) {
                        while (rows.next()) ids.add(rows.getInt(1));
                    }
                    Map<Integer, List<String>> catalog = new LinkedHashMap<>();
                    int inserted = 0;
                    for (Integer id : ids) {
                        List<String> saved = exists ? savedUrls(connection, id) : List.of();
                        List<String> urls = saved.isEmpty() ? storage.listPropertyImages(id) : saved;
                        for (String url : urls) {
                            if (url.length() > 255 || storage.managedKey(url)
                                    .filter(key -> key.startsWith("properties/" + id + "/")).isEmpty())
                                throw new IllegalStateException("Invalid image metadata for property " + id);
                        }
                        catalog.put(id, urls);
                        if (apply && saved.isEmpty()) {
                            try (var insert = connection.prepareStatement(
                                    "insert into property_image(property_id, object_key, url, sort_order) values (?, ?, ?, ?)")) {
                                for (int order = 0; order < urls.size(); order++) {
                                    insert.setInt(1, id);
                                    insert.setString(2, storage.managedKey(urls.get(order)).orElseThrow());
                                    insert.setString(3, urls.get(order));
                                    insert.setInt(4, order);
                                    insert.addBatch();
                                }
                                inserted += insert.executeBatch().length;
                            }
                        }
                    }
                    Properties snapshot = new Properties();
                    snapshot.setProperty("database", connection.getCatalog() == null ? "default" : connection.getCatalog());
                    catalog.forEach((id, urls) -> snapshot.setProperty("property." + id, String.join(",", urls)));
                    Path output = Path.of(manifest).toAbsolutePath();
                    Files.createDirectories(output.getParent());
                    try (var writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW)) {
                        snapshot.store(writer, "R2 image catalog snapshot; no object was uploaded or deleted");
                    }
                    if (apply) connection.commit(); else connection.rollback();
                    System.out.printf("%s: properties=%d images=%d inserted=%d manifest=%s%n", apply ? "APPLIED" : "DRY RUN",
                            ids.size(), catalog.values().stream().mapToInt(List::size).sum(), inserted, output);
                } catch (Exception ex) {
                    connection.rollback();
                    throw ex;
                }
            }
        }
    }

    private static List<String> savedUrls(Connection connection, int id) throws SQLException {
        List<String> urls = new ArrayList<>();
        try (var statement = connection.prepareStatement("select url from property_image where property_id = ? order by sort_order")) {
            statement.setInt(1, id);
            try (var rows = statement.executeQuery()) { while (rows.next()) urls.add(rows.getString(1)); }
        }
        return urls;
    }

    private static boolean tableExists(Connection connection) throws SQLException {
        try (var rows = connection.getMetaData().getTables(connection.getCatalog(), null, "property_image", new String[]{"TABLE"})) {
            return rows.next();
        }
    }

    private static void load(StandardEnvironment environment, String name, boolean optional) throws Exception {
        Path file = Path.of("src/main/resources", name);
        if (optional && !Files.exists(file)) return;
        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { properties.load(reader); }
        // System properties/environment take priority over local files; secret overrides base configuration.
        if (name.contains("secret")) {
            environment.getPropertySources().addBefore("application.properties", new PropertiesPropertySource(name, properties));
        } else environment.getPropertySources().addLast(new PropertiesPropertySource(name, properties));
    }
}
