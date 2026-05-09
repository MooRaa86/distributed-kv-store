package com.omar.store;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class KeyValueStore {

    private final Map<String, String> store = new ConcurrentHashMap<>();

    public synchronized void put(String key, String value) {
        store.put(key, value);
    }

    public String get(String key) {
        return store.get(key);
    }

    public boolean containsKey(String key) {
        return store.containsKey(key);
    }

    public synchronized void apply(StoreOperation operation) {
        if (operation.getType() == StoreOperation.Type.PUT) {
            store.put(operation.getKey(), operation.getValue());
        }
    }

    public int size() {
        return store.size();
    }

    @Override
    public String toString() {
        return store.toString();
    }
}
