package com.omar.raft;

import java.io.Serializable;

public class AppendEntriesResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int term;
    private final boolean success;

    public AppendEntriesResponse(int term, boolean success) {
        this.term = term;
        this.success = success;
    }

    public int getTerm() { return term; }
    public boolean isSuccess() { return success; }

    @Override
    public String toString() {
        return "AppendEntriesResponse{term=" + term + ", success=" + success + "}";
    }
}
