package com.paperiq.web;

public class AnalysisException extends ApiException {
    public AnalysisException(String message) { super(message); }
    public AnalysisException(String message, Throwable cause) { super(message, cause); }
}
