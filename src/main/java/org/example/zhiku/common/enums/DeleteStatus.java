package org.example.zhiku.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum DeleteStatus {
    ACTIVE(0),
    DELETING(1),
    DELETED(2);
    private final int code;

}
