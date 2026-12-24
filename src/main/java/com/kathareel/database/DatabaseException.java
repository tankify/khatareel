package com.kathareel.database;

/** The database could not be reached or refused a statement. */
public final class DatabaseException extends RuntimeException {

    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }
}
