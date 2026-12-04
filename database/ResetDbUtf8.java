import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Clean UTF-8 database reset tool: runs cv_dcms_v2_compact.sql + seed_cv_dcms_v2_compact.sql
 * with strict utf8mb4 connection and safe string-aware SQL statement splitting.
 */
public class ResetDbUtf8 {

    public static void main(String[] args) throws Exception {
        String url = "jdbc:mysql://localhost:3306/?useSSL=false&allowPublicKeyRetrieval=true"
                + "&serverTimezone=Asia/Ho_Chi_Minh&useUnicode=true&characterEncoding=UTF-8";
        String user = System.getProperty("db.user", "root");
        String pass = System.getProperty("db.pass", "class9stop");

        Path schemaPath = Path.of("database", "cv_dcms_v2_compact.sql");
        Path seedPath = Path.of("database", "seed_cv_dcms_v2_compact.sql");

        try (Connection conn = DriverManager.getConnection(url, user, pass);
             Statement st = conn.createStatement()) {
            st.execute("SET NAMES utf8mb4");
            int s1 = executeSqlFile(st, schemaPath);
            int s2 = executeSqlFile(st, seedPath);

            try (ResultSet rs = st.executeQuery(
                    "SELECT COUNT(*) AS tables_cnt FROM information_schema.tables WHERE table_schema='cv_dcms_v2_compact'")) {
                rs.next();
                System.out.printf("Reset OK: %d schema statements, %d seed statements, %d tables in cv_dcms_v2_compact.%n",
                        s1, s2, rs.getInt(1));
            }
            try (ResultSet rs = st.executeQuery(
                    "SELECT plan_id, plan_code, status, total_paid_amount, plan_name FROM cv_dcms_v2_compact.treatment_plans ORDER BY plan_id")) {
                while (rs.next()) {
                    System.out.printf("  PLAN id=%d code=%s status=%s paid=%s name=%s%n",
                            rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5));
                }
            }
        }
    }

    private static int executeSqlFile(Statement st, Path file) throws Exception {
        String sql = Files.readString(file, StandardCharsets.UTF_8);
        if (!sql.isEmpty() && sql.charAt(0) == '\uFEFF') {
            sql = sql.substring(1);
        }
        int count = 0;
        for (String stmt : splitSqlStatements(sql)) {
            try {
                st.execute(stmt);
                count++;
            } catch (Exception ex) {
                String preview = stmt.replaceAll("\\s+", " ");
                System.err.println("SQL FAILED in " + file.getFileName() + ": "
                        + preview.substring(0, Math.min(200, preview.length())));
                throw ex;
            }
        }
        return count;
    }

    private static List<String> splitSqlStatements(String sql) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inSingle = false;
        boolean inDouble = false;
        boolean inBacktick = false;
        boolean inLineComment = false;
        boolean inBlockComment = false;
        int n = sql.length();

        for (int i = 0; i < n; i++) {
            char c = sql.charAt(i);
            char next = (i + 1 < n) ? sql.charAt(i + 1) : '\0';

            if (inLineComment) {
                if (c == '\n') {
                    inLineComment = false;
                }
                continue;
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false;
                    i++;
                }
                continue;
            }
            if (!inSingle && !inDouble && !inBacktick) {
                if (c == '-' && next == '-') {
                    inLineComment = true;
                    i++;
                    continue;
                }
                if (c == '#') {
                    inLineComment = true;
                    continue;
                }
                if (c == '/' && next == '*') {
                    inBlockComment = true;
                    i++;
                    continue;
                }
            }

            if (c == '\\' && (inSingle || inDouble) && i + 1 < n) {
                cur.append(c).append(next);
                i++;
                continue;
            }
            if (c == '\'' && !inDouble && !inBacktick) {
                if (inSingle && next == '\'') {
                    cur.append("''");
                    i++;
                    continue;
                }
                inSingle = !inSingle;
            } else if (c == '"' && !inSingle && !inBacktick) {
                inDouble = !inDouble;
            } else if (c == '`' && !inSingle && !inDouble) {
                inBacktick = !inBacktick;
            } else if (c == ';' && !inSingle && !inDouble && !inBacktick) {
                String trimmed = cur.toString().trim();
                if (!trimmed.isEmpty()) {
                    out.add(trimmed);
                }
                cur.setLength(0);
                continue;
            }
            cur.append(c);
        }
        String tail = cur.toString().trim();
        if (!tail.isEmpty()) {
            out.add(tail);
        }
        return out;
    }
}
