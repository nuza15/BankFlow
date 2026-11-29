package bankflow.data;

/** A storage (database) problem, with a message that is safe to show to the user. */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) { super(message, cause); }
    public DataAccessException(String message) { super(message); }
}
