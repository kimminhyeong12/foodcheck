package com.foodcheck.foodcheck.member;

import lombok.Getter;

@Getter
public class DuplicateMemberException extends RuntimeException {
    private final String field;

    public DuplicateMemberException(String field, String message) {
        super(message);
        this.field = field;
    }
}