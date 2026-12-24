package com.kathareel.web;

/** The server refused a request, with the HTTP status that says why. */
final class WebException extends RuntimeException {

    private final int status;

    WebException(int status, String message) {
        super(message);
        this.status = status;
    }

    int status() {
        return status;
    }
}
