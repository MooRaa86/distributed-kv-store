package com.omar.log;

import com.omar.raft.RaftConstants;
import com.omar.store.KeyValueStore;
import com.omar.store.StoreOperation;

import java.util.ArrayList;
import java.util.List;

public class CommitManager {

    private int commitIndex = 0;
    private int lastApplied = 0;

    private final LogManager logManager;
    private final KeyValueStore kvStore;

    public CommitManager(LogManager logManager, KeyValueStore kvStore) {
        this.logManager = logManager;
        this.kvStore = kvStore;
    }

    public synchronized int getCommitIndex() {
        return commitIndex;
    }

    public synchronized void setCommitIndex(int commitIndex) {
        this.commitIndex = commitIndex;
    }

    public synchronized int getLastApplied() {
        return lastApplied;
    }

    public synchronized int computeNewCommitIndex(int currentTerm, int[] matchIndex) {
        for (int n = logManager.getLastLogIndex(); n > commitIndex; n--) {
            LogEntry entry = logManager.getEntry(n);
            if (entry != null && entry.getTerm() == currentTerm) {
                int replications = 1; // leader counts
                for (int mi : matchIndex) {
                    if (mi >= n) replications++;
                }
                if (replications >= RaftConstants.MAJORITY) {
                    return n;
                }
            }
        }
        return commitIndex;
    }

    public synchronized List<LogEntry> advanceCommitIndex(int newCommitIndex) {
        if (newCommitIndex <= commitIndex) {
            return new ArrayList<>();
        }
        List<LogEntry> newlyCommitted = new ArrayList<>();
        for (int i = commitIndex + 1; i <= newCommitIndex; i++) {
            LogEntry entry = logManager.getEntry(i);
            if (entry != null) {
                newlyCommitted.add(entry);
            }
        }
        commitIndex = newCommitIndex;
        return newlyCommitted;
    }

    public synchronized void applyCommittedEntries() {
        while (lastApplied < commitIndex) {
            lastApplied++;
            LogEntry entry = logManager.getEntry(lastApplied);
            if (entry != null && entry.getOperation() != null) {
                StoreOperation op = entry.getOperation();
                if (op.getType() == StoreOperation.Type.PUT) {
                    kvStore.put(op.getKey(), op.getValue());
                }
            }
        }
    }

    public synchronized void resetOnFollower(int leaderCommit) {
        if (leaderCommit > commitIndex) {
            int newCommitIndex = Math.min(leaderCommit, logManager.getLastLogIndex());
            if (newCommitIndex > commitIndex) {
                commitIndex = newCommitIndex;
                applyCommittedEntries();
            }
        }
    }
}
