package org.example.zhiku.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum EventType {
    KNOWLEDGE_BASE_DELETE("KNOWLEDGE_BASE_DELETE"),
    DOCUMENT_DELETE("DOCUMENT_DELETE"),
    DOCUMENT_PARSE("DOCUMENT_PARSE");
    private final String type;

}
