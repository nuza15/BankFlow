package bankflow.data;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/** Reads bankflow.properties (storage type and MySQL connection settings). */
public class StorageConfig {
    public final boolean mysql;
    public final String host, name, user, password, url;
    public final boolean ssl;
    public final int port;

    private StorageConfig(Properties p) {
        this.mysql = "mysql".equalsIgnoreCase(p.getProperty("storage", "file").trim());
        this.host = p.getProperty("db.host", "localhost").trim();
        this.port = Integer.parseInt(p.getProperty("db.port", "3306").trim());
        this.name = p.getProperty("db.name", "bankflow").trim();
        this.user = p.getProperty("db.user", "root").trim();
        this.password = p.getProperty("db.password", "");
        this.ssl = "true".equalsIgnoreCase(p.getProperty("db.ssl", "false").trim());
        String u = p.getProperty("db.url", "").trim();
        this.url = u.isEmpty() ? null : u;
    }

    /** Looks for the file given by -Dbankflow.config, then ./bankflow.properties, then ~/.bankflow/bankflow.properties. */
    public static StorageConfig load() {
        String custom = System.getProperty("bankflow.config");
        Path[] candidates = {
                custom == null ? null : Paths.get(custom),
                Paths.get("bankflow.properties"),
                Paths.get(System.getProperty("user.home"), ".bankflow", "bankflow.properties")};
        for (Path c : candidates) {
            if (c != null && Files.isRegularFile(c)) {
                Properties p = new Properties();
                try (InputStream in = Files.newInputStream(c)) { p.load(in); }
                catch (IOException e) { throw new DataAccessException("Could not read " + c + ": " + e.getMessage(), e); }
                return new StorageConfig(p);
            }
        }
        return null;
    }

    private static final String OPTIONS = "useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    public String jdbcUrl() { return url != null ? url : "jdbc:mysql://" + host + ":" + port + "/" + name + "?" + OPTIONS; }
    public String serverUrl() { return "jdbc:mysql://" + host + ":" + port + "/?" + OPTIONS; }
    public String describe() { return "MySQL " + (url != null ? url.replaceAll("\\?.*", "") : host + ":" + port + "/" + name); }
}
