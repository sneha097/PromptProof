package com.promptproof.hrassist.exception;

import java.util.Set;
import java.util.stream.Collectors;

public class UnsupportedFileTypeException extends RuntimeException {

    public UnsupportedFileTypeException(String extension, Set<String> supported) {
        super("Unsupported file type '" + (extension.isEmpty() ? "(none)" : "." + extension)
                + "'. Supported types: "
                + supported.stream().sorted().map(e -> "." + e).collect(Collectors.joining(", ")));
    }
}