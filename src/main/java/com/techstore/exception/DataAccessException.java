package com.techstore.exception;

import java.sql.SQLException;

public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public boolean esViolacionIntegridad() {
        for (Throwable cause = getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException) {
                String sqlState = sqlException.getSQLState();
                if ((sqlState != null && sqlState.startsWith("23")) || sqlException.getErrorCode() == 3819) {
                    return true;
                }
            }
        }
        return false;
    }
}