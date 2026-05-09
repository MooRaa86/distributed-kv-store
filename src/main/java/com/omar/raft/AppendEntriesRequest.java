package com.omar.raft;

import com.omar.log.LogEntry;

import java.io.Serializable;
import java.util.List;

public class AppendEntriesRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int term;
    private final int leaderId;
    private final int prevLogIndex;
    private final int prevLogTerm;
    private final List<LogEntry> entries;
    private final int leaderCommit;

    public AppendEntriesRequest(int term, int leaderId, int prevLogIndex,
                                int prevLogTerm, List<LogEntry> entries, int leaderCommit) {
        this.term = term;
        this.leaderId = leaderId;
        this.prevLogIndex = prevLogIndex;
        this.prevLogTerm = prevLogTerm;
        this.entries = entries;
        this.leaderCommit = leaderCommit;
    }

    public int getTerm() { return term; }
    public int getLeaderId() { return leaderId; }
    public int getPrevLogIndex() { return prevLogIndex; }
    public int getPrevLogTerm() { return prevLogTerm; }
    public List<LogEntry> getEntries() { return entries; }
    public int getLeaderCommit() { return leaderCommit; }

    public boolean isHeartbeat() {
        return entries == null || entries.isEmpty();
    }

    @Override
    public String toString() {
        return "AppendEntriesRequest{term=" + term + ", leaderId=" + leaderId +
                ", prevLogIndex=" + prevLogIndex + ", prevLogTerm=" + prevLogTerm +
                ", entries=" + (entries != null ? entries.size() : 0) +
                ", leaderCommit=" + leaderCommit + "}";
    }
}
