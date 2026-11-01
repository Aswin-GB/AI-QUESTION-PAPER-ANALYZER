package com.paperiq.web;

public class DatabaseConnectionException extends ApiException {
    public DatabaseConnectionException() { super("The database is temporarily unavailable. Please try again."); }
}
