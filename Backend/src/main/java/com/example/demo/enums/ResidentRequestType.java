package com.example.demo.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum ResidentRequestType {
    UPDATE_INFO, COMPLAINT, SUGGESTION;

    @JsonCreator
    public static ResidentRequestType fromJson(String value) {
        return valueOf(value);
    }
}
