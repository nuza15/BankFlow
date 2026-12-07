package bankflow.data;

import java.io.*;
import java.nio.file.*;

/** Stores the whole {@link Database} in one local file using Java serialization (works without a database server). */
public class FileTaskRepository extends InMemoryTaskRepository {
    private final Path file;

    public FileTaskRepository(Path file) {
        this.file = file;
        this.db = load();
    }

    public static Path defaultFile() {
        return Paths.get(System.getProperty("user.home"), ".bankflow", "bankflow.dat");
    }

    private Database load() {
        if (Files.exists(file)) {
            try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
                Database d = (Database) in.readObject();
                if (d.isValid()) return d;
                throw new IOException("data file from an older version");
            } catch (Exception e) {
                try { Files.move(file, file.resolveSibling("bankflow.corrupt-" + System.currentTimeMillis())); }
                catch (IOException ignored) { }
            }
        }
        Database fresh = new Database();
        fresh.initializeDefaults();
        db = fresh;
        flush();
        return fresh;
    }

    @Override public String describe() { return "local file"; }

    @Override public synchronized void flush() {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                out.writeObject(db);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new DataAccessException("Could not save data to " + file, e);
        }
    }
}
