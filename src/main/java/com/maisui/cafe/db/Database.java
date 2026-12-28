package com.maisui.cafe.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 本地 SQLite 数据库入口：负责定位数据文件、建表以及首次运行的演示数据。
 * 默认数据文件为运行目录下的 data/cafe.db，可用 -Dcafe.db=路径 覆盖。
 */
public final class Database {

    private static final Database INSTANCE = new Database();

    private final Path dbFile;

    static {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("缺少 SQLite JDBC 驱动", e);
        }
    }

    private Database() {
        String override = System.getProperty("cafe.db");
        dbFile = (override == null || override.isBlank())
                ? Paths.get("data", "cafe.db")
                : Paths.get(override);
    }

    public static Database getInstance() {
        return INSTANCE;
    }

    public Path getDbFile() {
        return dbFile.toAbsolutePath().normalize();
    }

    public void init() {
        try {
            Path parent = getDbFile().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode = WAL");
                for (String ddl : SCHEMA) {
                    statement.execute(ddl);
                }
            }
            new Seeder().seedIfEmpty();
        } catch (IOException | SQLException e) {
            throw new IllegalStateException("数据库初始化失败：" + e.getMessage(), e);
        }
    }

    public Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + getDbFile());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 3000");
        }
        return connection;
    }

    private static final String[] SCHEMA = {
            """
            CREATE TABLE IF NOT EXISTS category (
                id       INTEGER PRIMARY KEY AUTOINCREMENT,
                name     TEXT    NOT NULL UNIQUE,
                sort_no  INTEGER NOT NULL DEFAULT 0
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS product (
                id           INTEGER PRIMARY KEY AUTOINCREMENT,
                category_id  INTEGER NOT NULL REFERENCES category(id),
                name         TEXT    NOT NULL,
                price_cents  INTEGER NOT NULL CHECK (price_cents >= 0),
                stock        INTEGER NOT NULL DEFAULT 0 CHECK (stock >= 0),
                active       INTEGER NOT NULL DEFAULT 1,
                created_at   TEXT    NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS orders (
                id            INTEGER PRIMARY KEY AUTOINCREMENT,
                order_no      TEXT    NOT NULL UNIQUE,
                created_at    TEXT    NOT NULL,
                total_cents   INTEGER NOT NULL,
                discount_cents INTEGER NOT NULL DEFAULT 0,
                paid_cents    INTEGER NOT NULL,
                pay_method    TEXT    NOT NULL,
                status        TEXT    NOT NULL DEFAULT 'PAID',
                refunded_at   TEXT
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS order_item (
                id               INTEGER PRIMARY KEY AUTOINCREMENT,
                order_id         INTEGER NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
                product_id       INTEGER NOT NULL REFERENCES product(id),
                product_name     TEXT    NOT NULL,
                unit_price_cents INTEGER NOT NULL,
                qty              INTEGER NOT NULL CHECK (qty > 0),
                subtotal_cents   INTEGER NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS stock_log (
                id          INTEGER PRIMARY KEY AUTOINCREMENT,
                product_id  INTEGER NOT NULL REFERENCES product(id),
                change_qty  INTEGER NOT NULL,
                type        TEXT    NOT NULL,
                note        TEXT,
                created_at  TEXT    NOT NULL
            )
            """,
            "CREATE INDEX IF NOT EXISTS idx_product_category ON product(category_id)",
            "CREATE INDEX IF NOT EXISTS idx_order_created ON orders(created_at)",
            "CREATE INDEX IF NOT EXISTS idx_item_order ON order_item(order_id)",
            "CREATE INDEX IF NOT EXISTS idx_stock_product ON stock_log(product_id)"
    };
}
