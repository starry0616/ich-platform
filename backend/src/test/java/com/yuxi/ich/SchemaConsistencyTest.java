package com.yuxi.ich;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * H2 与 MySQL DDL 结构一致性测试（2026-12 答辩前加固）。
 *
 * <p>不依赖运行中的数据库：直接解析两份 schema 文件（H2 用于开发演示，
 * MySQL 用于生产），逐表对比表名、列名集合与关键索引名，确保手动维护的双份 DDL 未漂移。
 *
 * <p>已知合理差异（已被解析器归一处理）：
 * <ul>
 *   <li>MySQL 用反引号包围标识符，H2 不用</li>
 *   <li>MySQL 的 COMMENT / ENGINE / CHARSET 子句与 H2 写法略有不同</li>
 *   <li>H2 唯一约束可能写为 {@code UNIQUE (...)}，MySQL 写为 {@code UNIQUE KEY name (...)}</li>
 *   <li>类型方言差异（如 LONGTEXT vs TEXT、ON UPDATE CURRENT_TIMESTAMP）不在列类型精确比对范围内</li>
 * </ul>
 */
@DisplayName("H2 与 MySQL DDL 结构一致性")
class SchemaConsistencyTest {

    private static final Path MYSQL_SCHEMA = Paths.get("..", "sql", "00_schema.sql");
    private static final Path H2_SCHEMA = Paths.get("src", "main", "resources", "db", "schema-h2.sql");

    private static final Pattern TABLE_PATTERN = Pattern.compile("CREATE TABLE\\s+(?:`?(\\w+)`?)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern COLUMN_PATTERN = Pattern.compile("^\\s*(`?)(\\w+)\\1\\s+([A-Z]+)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern CONSTRAINT_OR_INDEX_LINE = Pattern.compile(
            "^\\s*(?:PRIMARY\\s+KEY|UNIQUE\\s+(?:KEY|INDEX)|UNIQUE\\s*\\(|FULLTEXT\\s+(?:KEY|INDEX)|KEY\\b|INDEX\\b|CONSTRAINT\\b|FOREIGN\\s+KEY)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern INDEX_PATTERN = Pattern.compile(
            "(?<!FULLTEXT\\s)(UNIQUE\\s+)?(?:KEY|INDEX)\\s+(?:`?\\w+`?\\s*)?\\(([^)]+)\\)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

    private static final String[] CRITICAL_TABLES = {
            "ich_project", "ich_activity", "act_signup", "interaction",
            "ich_inheritor", "cms_article", "sys_user", "ai_chat"
    };

    @Nested
    @DisplayName("表名一致性")
    class TableNames {

        @Test
        @DisplayName("两份 DDL 应包含相同数量的表")
        void shouldHaveSameTableCount() throws IOException {
            Set<String> mysqlTables = extractTableNames(MYSQL_SCHEMA);
            Set<String> h2Tables = extractTableNames(H2_SCHEMA);
            assertEquals(mysqlTables.size(), h2Tables.size(),
                    "MySQL 有 " + mysqlTables.size() + " 张表，H2 有 " + h2Tables.size() + " 张表，数量不一致");
        }

        @Test
        @DisplayName("MySQL 中的每张表都应在 H2 中存在")
        void mysqlTablesShouldExistInH2() throws IOException {
            Set<String> mysqlTables = extractTableNames(MYSQL_SCHEMA);
            Set<String> h2Tables = extractTableNames(H2_SCHEMA);
            Set<String> missing = new LinkedHashSet<>(mysqlTables);
            missing.removeAll(h2Tables);
            assertTrue(missing.isEmpty(),
                    "MySQL 有而 H2 缺失的表: " + missing);
        }

        @Test
        @DisplayName("H2 中的每张表都应在 MySQL 中存在")
        void h2TablesShouldExistInMysql() throws IOException {
            Set<String> mysqlTables = extractTableNames(MYSQL_SCHEMA);
            Set<String> h2Tables = extractTableNames(H2_SCHEMA);
            Set<String> missing = new LinkedHashSet<>(h2Tables);
            missing.removeAll(mysqlTables);
            assertTrue(missing.isEmpty(),
                    "H2 有而 MySQL 缺失的表: " + missing);
        }
    }

    @Nested
    @DisplayName("列名一致性（全表与关键业务表）")
    class ColumnConsistency {

        @Test
        @DisplayName("所有公共表的列名集合应在 MySQL 与 H2 DDL 中完全一致")
        void allTablesShouldHaveConsistentColumns() throws IOException {
            String mysqlContent = Files.readString(MYSQL_SCHEMA);
            String h2Content = Files.readString(H2_SCHEMA);
            Set<String> commonTables = extractTableNames(MYSQL_SCHEMA);
            commonTables.retainAll(extractTableNames(H2_SCHEMA));
            assertFalse(commonTables.isEmpty(), "未能解析到任何公共表");

            StringBuilder issues = new StringBuilder();
            for (String table : commonTables) {
                Set<String> mysqlCols = extractColumnsForTable(mysqlContent, table);
                Set<String> h2Cols = extractColumnsForTable(h2Content, table);
                assertFalse(mysqlCols.isEmpty(), "MySQL 表解析不到列定义: " + table);
                assertFalse(h2Cols.isEmpty(), "H2 表解析不到列定义: " + table);

                Set<String> mysqlOnly = new LinkedHashSet<>(mysqlCols);
                mysqlOnly.removeAll(h2Cols);
                Set<String> h2Only = new LinkedHashSet<>(h2Cols);
                h2Only.removeAll(mysqlCols);
                if (!mysqlOnly.isEmpty()) {
                    issues.append("\n  ").append(table).append(" MySQL 独有列: ").append(mysqlOnly);
                }
                if (!h2Only.isEmpty()) {
                    issues.append("\n  ").append(table).append(" H2 独有列: ").append(h2Only);
                }
            }
            assertTrue(issues.isEmpty(),
                    "以下表在 MySQL(00_schema.sql) 与 H2(schema-h2.sql) 之间存在列定义漂移:" + issues);
        }

        @Test
        @DisplayName("关键业务表（含 cms_article.favorite_count）必须包含核心业务列")
        void criticalTablesShouldContainRequiredColumns() throws IOException {
            String mysqlContent = Files.readString(MYSQL_SCHEMA);
            String h2Content = Files.readString(H2_SCHEMA);

            for (String table : CRITICAL_TABLES) {
                Set<String> mysqlCols = extractColumnsForTable(mysqlContent, table);
                Set<String> h2Cols = extractColumnsForTable(h2Content, table);
                assertEquals(mysqlCols, h2Cols, "关键业务表列集合不一致: " + table);
            }

            assertTrue(extractColumnsForTable(mysqlContent, "cms_article").contains("favorite_count"),
                    "sql/00_schema.sql 的 cms_article 缺少 favorite_count 列");
            assertTrue(extractColumnsForTable(h2Content, "cms_article").contains("favorite_count"),
                    "schema-h2.sql 的 cms_article 缺少 favorite_count 列");
        }
    }

    @Nested
    @DisplayName("索引一致性（关键业务表）")
    class IndexConsistency {

        @Test
        @DisplayName("关键业务表的索引应在两份 DDL 中保持一致")
        void criticalTableIndexesShouldBeConsistent() throws IOException {
            String mysqlContent = Files.readString(MYSQL_SCHEMA);
            String h2Content = Files.readString(H2_SCHEMA);

            StringBuilder issues = new StringBuilder();
            for (String table : CRITICAL_TABLES) {
                Set<String> mysqlIdx = extractIndexesForTable(mysqlContent, table);
                Set<String> h2Idx = extractIndexesForTable(h2Content, table);
                Set<String> mysqlOnly = new LinkedHashSet<>(mysqlIdx);
                mysqlOnly.removeAll(h2Idx);
                Set<String> h2Only = new LinkedHashSet<>(h2Idx);
                h2Only.removeAll(mysqlIdx);
                if (!mysqlOnly.isEmpty()) {
                    issues.append("\n  ").append(table).append(" MySQL 独有索引: ").append(mysqlOnly);
                }
                if (!h2Only.isEmpty()) {
                    issues.append("\n  ").append(table).append(" H2 独有索引: ").append(h2Only);
                }
            }
            assertTrue(issues.isEmpty(),
                    "以下关键表存在索引差异（若 H2 缺少 idx_target 等复合索引，需评估演示环境查询性能是否可接受）:" + issues);
        }
    }

    // ---- helper methods ----

    static Set<String> extractTableNames(Path schemaFile) throws IOException {
        String content = Files.readString(schemaFile);
        Set<String> names = new LinkedHashSet<>();
        Matcher m = TABLE_PATTERN.matcher(content);
        while (m.find()) {
            String name = m.group(1);
            if (name != null) names.add(name.toLowerCase());
        }
        return names;
    }

    static String extractTableBlock(String content, String tableName) {
        String cleaned = BLOCK_COMMENT.matcher(content).replaceAll("");
        Pattern p = Pattern.compile(
                "CREATE\\s+TABLE\\s+`?" + Pattern.quote(tableName) + "`?\\s*\\(",
                Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(cleaned);
        if (!m.find()) {
            return null;
        }
        int tableStart = m.start();
        int blockEnd = cleaned.indexOf(";", tableStart);
        if (blockEnd < 0) {
            blockEnd = cleaned.length();
        }
        return cleaned.substring(tableStart, blockEnd);
    }

    static Set<String> extractColumnsForTable(String content, String tableName) {
        Set<String> columns = new LinkedHashSet<>();
        String block = extractTableBlock(content, tableName);
        if (block == null) {
            return columns;
        }
        int openParen = block.indexOf('(');
        int closeParen = block.lastIndexOf(')');
        if (openParen < 0 || closeParen <= openParen) {
            return columns;
        }
        String body = block.substring(openParen + 1, closeParen);
        for (String rawLine : body.split("\\r?\\n")) {
            String line = stripLineComment(rawLine).trim();
            if (line.isEmpty()) {
                continue;
            }
            if (CONSTRAINT_OR_INDEX_LINE.matcher(line).find()) {
                continue;
            }
            Matcher m = COLUMN_PATTERN.matcher(line);
            if (m.find()) {
                columns.add(m.group(2).toLowerCase());
            }
        }
        return columns;
    }

    private static String stripLineComment(String line) {
        boolean inSingleQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\'') {
                inSingleQuote = !inSingleQuote;
            } else if (!inSingleQuote && c == '-' && i + 1 < line.length() && line.charAt(i + 1) == '-') {
                return line.substring(0, i);
            }
        }
        return line;
    }

    /**
     * 提取表内普通索引与唯一索引的归一化签名（如 {@code UNIQUE(username)} / {@code INDEX(target_type,target_id)}）。
     *
     * <p>说明：H2 索引名全库唯一，无法与 MySQL 复用同名索引（如多表均叫 idx_status），
     * 因此按「是否唯一 + 归一化列序」比对语义等价性；MySQL 独有的 FULLTEXT KEY 因 H2 无对应语法被显式跳过。
     */
    static Set<String> extractIndexesForTable(String content, String tableName) {
        Set<String> indexes = new LinkedHashSet<>();
        String block = extractTableBlock(content, tableName);
        if (block == null) {
            return indexes;
        }
        int openParen = block.indexOf('(');
        int closeParen = block.lastIndexOf(')');
        if (openParen < 0 || closeParen <= openParen) {
            return indexes;
        }
        String body = block.substring(openParen + 1, closeParen);
        for (String rawLine : body.split("\\r?\\n")) {
            String line = stripLineComment(rawLine).trim();
            if (line.isEmpty() || line.toUpperCase().startsWith("PRIMARY KEY")
                    || line.toUpperCase().startsWith("FULLTEXT ")) {
                continue;
            }
            Matcher m = INDEX_PATTERN.matcher(line);
            if (m.find()) {
                boolean unique = m.group(1) != null;
                String cols = m.group(2).replace("`", "").replaceAll("\\s+", "").toLowerCase();
                indexes.add((unique ? "UNIQUE(" : "INDEX(") + cols + ")");
            }
        }
        return indexes;
    }
}