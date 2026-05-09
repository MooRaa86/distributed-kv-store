package com.omar.node;

import com.omar.raft.AppendEntriesRequest;
import com.omar.raft.AppendEntriesResponse;
import com.omar.raft.RaftConstants;
import com.omar.log.LogEntry;
import com.omar.rmi.RaftRemote;
import com.omar.util.ThreadUtil;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class HeartbeatManager {

    private final RaftNode node;
    private final ClusterConfig config;
    private final ScheduledExecutorService scheduler;
    private ScheduledFuture<?> heartbeatTask;
    private final int[] nextIndex;
    private final int[] matchIndex;

    public HeartbeatManager(RaftNode node, ClusterConfig config) {
        this.node = node;
        this.config = config;
        int peers = config.getClusterSize();
        this.nextIndex = new int[peers];
        this.matchIndex = new int[peers];
        this.scheduler = ThreadUtil.newSingleThreadScheduledExecutor("heartbeat-" + node.getNodeId());
    }

    public void start() {
        resetIndices();
        heartbeatTask = scheduler.scheduleAtFixedRate(
                this::sendHeartbeats, 0,
                RaftConstants.HEARTBEAT_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        if (heartbeatTask != null) {
            heartbeatTask.cancel(false);
            heartbeatTask = null;
        }
    }

    public void resetIndices() {
        int lastLogIndex = node.getLogManager().getLastLogIndex();
        for (int i = 0; i < nextIndex.length; i++) {
            nextIndex[i] = lastLogIndex + 1;
            matchIndex[i] = 0;
        }
    }

    private void sendHeartbeats() {
        if (node.getState() != NodeState.LEADER) return;

        for (NodeInfo peer : config.getPeers(node.getNodeId())) {
            new Thread(() -> sendAppendEntries(peer)).start();
        }
    }

    private void sendAppendEntries(NodeInfo peer) {
        int peerId = peer.getNodeId();
        int prevLogIndex = nextIndex[peerId] - 1;
        int prevLogTerm = node.getLogManager().getTermAtIndex(prevLogIndex);
        List<LogEntry> entries = node.getLogManager().getEntriesFrom(nextIndex[peerId]);

        AppendEntriesRequest request = new AppendEntriesRequest(
                node.getCurrentTerm(), node.getNodeId(),
                prevLogIndex, prevLogTerm, entries,
                node.getCommitManager().getCommitIndex()
        );

        try {
            Registry registry = LocateRegistry.getRegistry(peer.getHost(), peer.getPort());
            RaftRemote remote = (RaftRemote) registry.lookup(RaftConstants.RMI_SERVICE_NAME);
            AppendEntriesResponse response = remote.appendEntries(request);
            handleResponse(peerId, response);
        } catch (Exception e) {
            // Peer unreachable, will retry next heartbeat
        }
    }

    private void handleResponse(int peerId, AppendEntriesResponse response) {
        if (response.getTerm() > node.getCurrentTerm()) {
            node.stepDown(response.getTerm());
            return;
        }

        if (response.isSuccess()) {
            nextIndex[peerId] = node.getLogManager().getLastLogIndex() + 1;
            matchIndex[peerId] = node.getLogManager().getLastLogIndex();
            tryAdvanceCommit();
        } else {
            if (nextIndex[peerId] > 1) {
                nextIndex[peerId]--;
            }
        }
    }

    private void tryAdvanceCommit() {
        int newCommit = node.getCommitManager().computeNewCommitIndex(
                node.getCurrentTerm(), matchIndex);
        if (newCommit > node.getCommitManager().getCommitIndex()) {
            node.getCommitManager().advanceCommitIndex(newCommit);
            node.getCommitManager().applyCommittedEntries();
            node.notifyCommit();
        }
    }

    public void sendHeartbeatsNow() {
        if (node.getState() != NodeState.LEADER) return;
        for (NodeInfo peer : config.getPeers(node.getNodeId())) {
            new Thread(() -> sendAppendEntries(peer)).start();
        }
    }

    public int getNextIndex(int peerId) { return nextIndex[peerId]; }
    public int getMatchIndex(int peerId) { return matchIndex[peerId]; }
}
