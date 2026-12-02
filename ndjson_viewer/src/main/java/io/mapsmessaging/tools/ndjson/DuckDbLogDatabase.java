/*
 * Copyright [ 2024 - 2026 ] MapsMessaging B.V.
 * Licensed under the Apache License, Version 2.0 with the Commons Clause.
 */
package io.mapsmessaging.tools.ndjson;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;

final class DuckDbLogDatabase implements AutoCloseable {

  static final String TOPICS_SQL =
      "SELECT topic, count(*) AS records FROM maps_log GROUP BY topic ORDER BY topic";
  static final String MAVLINK_TOPICS_SQL =
      "SELECT topic, count(*) AS records FROM mavlink_log GROUP BY topic ORDER BY topic";

  private final Connection connection;

  DuckDbLogDatabase(Path database) throws SQLException, IOException {
    if (database == null) {
      connection = DriverManager.getConnection("jdbc:duckdb:");
      return;
    }

    Path absoluteDatabase = database.toAbsolutePath().normalize();
    Path parent = absoluteDatabase.getParent();
    if (parent != null) {
      Files.createDirectories(parent);
    }
    connection = DriverManager.getConnection("jdbc:duckdb:" + absoluteDatabase);
  }

  long load(List<Path> inputFiles) throws SQLException {
    try (Statement statement = connection.createStatement()) {
      statement.execute("DROP VIEW IF EXISTS mavlink_log");
      statement.execute("DROP VIEW IF EXISTS maps_log");
      statement.execute("DROP TABLE IF EXISTS raw_log");
      statement.execute(
          "CREATE TABLE raw_log AS SELECT * FROM read_ndjson_auto("
              + toDuckDbFileList(inputFiles)
              + ", union_by_name = true, filename = true, ignore_errors = true)");

      boolean hasOpaqueData = hasColumn("raw_log", "opaqueData");
      boolean hasTopic = hasColumn("raw_log", "topic");
      String decodedColumns =
          hasOpaqueData
              ? ", try(decode(from_base64(opaqueData))) AS decoded_text"
                  + ", try_cast(try(decode(from_base64(opaqueData))) AS JSON) AS payload"
              : ", NULL::VARCHAR AS decoded_text, NULL::JSON AS payload";
      statement.execute("CREATE VIEW maps_log AS SELECT *" + decodedColumns + " FROM raw_log");
      statement.execute(
          hasTopic
              ? "CREATE VIEW mavlink_log AS SELECT * FROM maps_log WHERE lower(coalesce(topic, '')) LIKE '%mavlink%'"
              : "CREATE VIEW mavlink_log AS SELECT * FROM maps_log WHERE false");

      try (ResultSet resultSet = statement.executeQuery("SELECT count(*) FROM raw_log")) {
        resultSet.next();
        return resultSet.getLong(1);
      }
    }
  }

  DatabaseSummary databaseSummary() throws SQLException {
    List<TableName> tables = new java.util.ArrayList<>();
    try (Statement statement = connection.createStatement();
        ResultSet resultSet =
            statement.executeQuery(
                "SELECT table_catalog, table_schema, table_name "
                    + "FROM information_schema.tables "
                    + "WHERE table_type = 'BASE TABLE' "
                    + "AND table_schema NOT IN ('information_schema', 'pg_catalog') "
                    + "ORDER BY table_catalog, table_schema, table_name")) {
      while (resultSet.next()) {
        tables.add(
            new TableName(
                resultSet.getString("table_catalog"),
                resultSet.getString("table_schema"),
                resultSet.getString("table_name")));
      }
    }

    long records = 0;
    for (TableName table : tables) {
      String qualifiedName =
          quoteIdentifier(table.catalog())
              + "."
              + quoteIdentifier(table.schema())
              + "."
              + quoteIdentifier(table.name());
      try (Statement statement = connection.createStatement();
          ResultSet resultSet = statement.executeQuery("SELECT count(*) FROM " + qualifiedName)) {
        resultSet.next();
        records += resultSet.getLong(1);
      }
    }
    List<String> names = tables.stream().map(TableName::displayName).toList();
    return new DatabaseSummary(tables.size(), records, names);
  }

  private String quoteIdentifier(String value) {
    return "\"" + value.replace("\"", "\"\"") + "\"";
  }

  Query query(String sql) throws SQLException {
    return query(sql, 0);
  }

  Query query(String sql, int maxRows) throws SQLException {
    if (maxRows < 0) {
      throw new IllegalArgumentException("maxRows must be zero or greater");
    }

    Statement statement = connection.createStatement();
    try {
      if (maxRows > 0) {
        statement.setMaxRows(maxRows);
      }
      boolean hasResultSet = statement.execute(sql);
      ResultSet resultSet = hasResultSet ? statement.getResultSet() : null;
      return new Query(statement, resultSet, statement.getLargeUpdateCount());
    } catch (SQLException exception) {
      statement.close();
      throw exception;
    }
  }

  List<String> columns(String relation) throws SQLException {
    if (!relation.matches("[A-Za-z_][A-Za-z0-9_]*")) {
      throw new IllegalArgumentException("Invalid relation name: " + relation);
    }
    try (Statement statement = connection.createStatement();
        ResultSet resultSet = statement.executeQuery("DESCRIBE " + relation)) {
      java.util.ArrayList<String> columns = new java.util.ArrayList<>();
      while (resultSet.next()) {
        columns.add(resultSet.getString("column_name") + " " + resultSet.getString("column_type"));
      }
      return List.copyOf(columns);
    }
  }

  private boolean hasColumn(String table, String column) throws SQLException {
    return columns(table).stream()
        .map(value -> value.substring(0, value.indexOf(' ')).toLowerCase(Locale.ROOT))
        .anyMatch(column.toLowerCase(Locale.ROOT)::equals);
  }

  private String toDuckDbFileList(List<Path> inputFiles) {
    return inputFiles.stream()
        .map(Path::toString)
        .map(this::quoteSqlString)
        .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
  }

  private String quoteSqlString(String value) {
    return "'" + value.replace("'", "''") + "'";
  }

  @Override
  public void close() throws SQLException {
    connection.close();
  }

  record DatabaseSummary(int tableCount, long recordCount, List<String> tableNames) {}

  private record TableName(String catalog, String schema, String name) {
    String displayName() {
      return "main".equalsIgnoreCase(schema) ? name : schema + "." + name;
    }
  }

  record Query(Statement statement, ResultSet resultSet, long updateCount)
      implements AutoCloseable {

    boolean hasResultSet() {
      return resultSet != null;
    }

    @Override
    public void close() throws SQLException {
      statement.close();
    }
  }
}
