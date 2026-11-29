package com.urlshorter.exception;

public class DuplicateSlugException extends RuntimeException {

    public DuplicateSlugException(String slug) {
        super("Short slug is already in use: " + slug);
    }
}
