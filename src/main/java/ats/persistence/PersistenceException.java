package ats.persistence;

/** A database error. Unchecked, so domain code does not need SQL try/catch. */
public class PersistenceException extends RuntimeException {
    public PersistenceException(String message, Throwable cause) {
        super(message + ": " + cause.getMessage(), cause);
    }
}
