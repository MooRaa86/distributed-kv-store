package com.omar.log;

import com.omar.store.StoreOperation;

import java.io.Serializable;

public class LogEntry implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int term;
    private final int index;
    private final StoreOperation operation;

    public LogEntry(int term, int index, StoreOperation operation) {
        this.term = term;
        this.index = index;
        this.operation = operation;
    }

    public int getTerm() { return term; }
    public int getIndex() { return index; }
    public StoreOperation getOperation() { return operation; }

    @Override
    public String toString() {
        return "LogEntry{term=" + term + ", index=" + index + ", op=" + operation + "}";
    }
}
