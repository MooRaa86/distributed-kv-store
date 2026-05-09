package com.omar.log;

import com.omar.store.StoreOperation;

import java.util.ArrayList;
import java.util.List;

public class LogManager {

    private final List<LogEntry> log = new ArrayList<>();

    public LogManager() {
        // Index 0 is a sentinel entry (term 0, index 0) to simplify 1-based indexing
        log.add(new LogEntry(0, 0, null));
    }

    public synchronized int appendEntry(int term, StoreOperation operation) {
        int newIndex = getLastLogIndex() + 1;
        log.add(new LogEntry(term, newIndex, operation));
        return newIndex;
    }

    public synchronized void appendEntries(int prevLogIndex, List<LogEntry> entries) {
        for (LogEntry entry : entries) {
            int idx = entry.getIndex();
            if (idx <= getLastLogIndex()) {
                // Overwrite if term differs (log consistency fix)
                LogEntry existing = log.get(idx);
                if (existing.getTerm() != entry.getTerm()) {
                    // Conflict: remove from this index onward
                    truncateFrom(idx);
                    log.add(entry);
                }
            } else {
                log.add(entry);
            }
        }
    }

    public synchronized LogEntry getEntry(int index) {
        if (index < 0 || index >= log.size()) {
            return null;
        }
        return log.get(index);
    }

    public synchronized int getLastLogIndex() {
        return log.size() - 1;
    }

    public synchronized int getLastLogTerm() {
        if (log.isEmpty()) return 0;
        return log.get(log.size() - 1).getTerm();
    }

    public synchronized int getTermAtIndex(int index) {
        if (index < 0 || index >= log.size()) {
            return -1;
        }
        return log.get(index).getTerm();
    }

    public synchronized boolean containsMatchingEntry(int prevLogIndex, int prevLogTerm) {
        if (prevLogIndex == 0) return true;
        if (prevLogIndex >= log.size()) return false;
        return log.get(prevLogIndex).getTerm() == prevLogTerm;
    }

    public synchronized void truncateFrom(int fromIndex) {
        while (log.size() > fromIndex) {
            log.remove(log.size() - 1);
        }
    }

    public synchronized List<LogEntry> getEntriesFrom(int startIndex) {
        if (startIndex >= log.size()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(log.subList(startIndex, log.size()));
    }

    public synchronized int size() {
        return log.size() - 1; // Exclude sentinel
    }
}
