package com.example.demo.common.service;

import static org.assertj.core.api.Assertions.*;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

class FilteringMigrationRepositoryIT {
    @Test
    void v10UpgradePreservesUnknownHistoryAndTracksNewRows() throws Exception {
        try (var db =
                new PostgreSQLContainer(
                        System.getProperty("test.postgres.image", "postgres:18-alpine"))) {
            db.start();
            Flyway.configure()
                    .dataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword())
                    .target("10")
                    .load()
                    .migrate();
            try (var connection =
                            java.sql.DriverManager.getConnection(
                                    db.getJdbcUrl(), db.getUsername(), db.getPassword());
                    var sql = connection.createStatement()) {
                sql.execute(
                        "insert into users(id,joined_at,account_status,username)"
                            + " values(900001,current_timestamp,'ACTIVE','historical-owner')");
                sql.execute(
                        "insert into shops(id,owner_id,join_date,address,shop_name,shop_status)"
                            + " values(900001,900001,current_timestamp,'Address','Shop','ACTIVE')");
                sql.execute("insert into categories(id,category_name) values(900001,'Category')");
                sql.execute(
                        "insert into products(id,shop_id,category_id,product_name,product_status)"
                            + " values(900001,900001,900001,'Old','INACTIVE')");
                Flyway.configure()
                        .dataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword())
                        .load()
                        .migrate();
                sql.execute("update products set product_status='ACTIVE' where id=900001");
                try (var row =
                        sql.executeQuery(
                                "select first_published_at,publication_history_unknown from"
                                    + " products where id=900001")) {
                    row.next();
                    assertThat(row.getObject(1)).isNull();
                    assertThat(row.getBoolean(2)).isTrue();
                }
                sql.execute(
                        "insert into products(id,shop_id,category_id,product_name,product_status)"
                            + " values(900002,900001,900001,'New','DRAFT')");
                sql.execute("update products set product_status='ACTIVE' where id=900002");
                Object first;
                try (var row =
                        sql.executeQuery(
                                "select first_published_at,publication_history_unknown from"
                                    + " products where id=900002")) {
                    row.next();
                    first = row.getObject(1);
                    assertThat(first).isNotNull();
                    assertThat(row.getBoolean(2)).isFalse();
                }
                sql.execute("update products set product_status='INACTIVE' where id=900002");
                sql.execute("update products set product_status='ACTIVE' where id=900002");
                try (var row =
                        sql.executeQuery(
                                "select first_published_at from products where id=900002")) {
                    row.next();
                    assertThat(row.getObject(1)).isEqualTo(first);
                }
            }
        }
    }
}
