package com.omar.store;

import java.io.Serializable;

public class StoreOperation implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Type {
        PUT, GET
    }

    private final Type type;
    private final String key;
    private final String value;

    public StoreOperation(Type type, String key, String value) {
        this.type = type;
        this.key = key;
        this.value = value;
    }

    public static StoreOperation put(String key, String value) {
        return new StoreOperation(Type.PUT, key, value);
    }

    public static StoreOperation get(String key) {
        return new StoreOperation(Type.GET, key, null);
    }

    public Type getType() { return type; }
    public String getKey() { return key; }
    public String getValue() { return value; }

    @Override
    public String toString() {
        if (type == Type.GET) {
            return "GET(" + key + ")";
        }
        return "PUT(" + key + ", " + value + ")";
    }
}
