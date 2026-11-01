package com.paperiq.web;

public class DocumentParsingException extends ApiException {
    public DocumentParsingException(String message) { super(message); }
    public DocumentParsingException(String message, Throwable cause) { super(message, cause); }
}
