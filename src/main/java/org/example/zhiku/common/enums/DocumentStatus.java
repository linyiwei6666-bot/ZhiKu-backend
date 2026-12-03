package org.example.zhiku.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum DocumentStatus {
    PENDING("PENDING"),
    PARSING("PARSING"),
    EMBEDDING("EMBEDDING"),
    COMPLETED("COMPLETED"),
    FAILED("FAILED"),
    DELETING("DELETING"),
    DELETED("DELETED");

    private final String code;
}
