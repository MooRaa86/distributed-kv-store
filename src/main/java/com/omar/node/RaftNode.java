package com.omar.node;

import com.omar.log.CommitManager;
import com.omar.log.LogManager;
import com.omar.raft.AppendEntriesRequest;
import com.omar.raft.AppendEntriesResponse;
import com.omar.raft.ClientResponse;
import com.omar.raft.RequestVoteRequest;
import com.omar.raft.RequestVoteResponse;
import com.omar.raft.RaftConstants;
import com.omar.rmi.RaftRemoteImpl;
import com.omar.store.KeyValueStore;
import com.omar.store.StoreOperation;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class RaftNode implements RaftRemoteImpl.RaftNodeHandler {

    private final int nodeId;
    private final ClusterConfig config;

    private volatile NodeState state = NodeState.FOLLOWER;
    private volatile int currentTerm = 0;
    private volatile int votedFor = -1;
    private volatile int leaderId = -1;

    private final LogManager logManager;
    private final KeyValueStore kvStore;
    private final CommitManager commitManager;
    private final ElectionManager electionManager;
    private final HeartbeatManager heartbeatManager;

    private final Object commitLock = new Object();
    private volatile int pendingCommitIndex = -1;

    public RaftNode(int nodeId, ClusterConfig config) {
        this.nodeId = nodeId;
        this.config = config;
        this.logManager = new LogManager();
        this.kvStore = new KeyValueStore();
        this.commitManager = new CommitManager(logManager, kvStore);
        this.electionManager = new ElectionManager(this, config);
        this.heartbeatManager = new HeartbeatManager(this, config);
    }

    public void start() {
        try {
            NodeInfo self = config.getNode(nodeId);
            Registry registry = LocateRegistry.createRegistry(self.getPort());
            RaftRemoteImpl remote = new RaftRemoteImpl(this);
            registry.rebind(RaftConstants.RMI_SERVICE_NAME, remote);
            System.out.println("[Node " + nodeId + "] RMI server started on port " + self.getPort());

            electionManager.startElectionTimer();
            System.out.println("[Node " + nodeId + "] Election timer started, waiting for leader...");
        } catch (Exception e) {
            System.err.println("[Node " + nodeId + "] Failed to start: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ==================== Raft RPC Handlers ====================

    @Override
    public synchronized RequestVoteResponse handleRequestVote(RequestVoteRequest request) {
        if (request.getTerm() < currentTerm) {
            return new RequestVoteResponse(currentTerm, false);
        }

        if (request.getTerm() > currentTerm) {
            stepDown(request.getTerm());
        }

        boolean voteGranted = false;
        if (votedFor == -1 || votedFor == request.getCandidateId()) {
            boolean logIsOk = request.getLastLogTerm() > logManager.getLastLogTerm() ||
                    (request.getLastLogTerm() == logManager.getLastLogTerm() &&
                            request.getLastLogIndex() >= logManager.getLastLogIndex());
            if (logIsOk) {
                votedFor = request.getCandidateId();
                voteGranted = true;
                electionManager.resetElectionTimer();
            }
        }

        return new RequestVoteResponse(currentTerm, voteGranted);
    }

    @Override
    public synchronized AppendEntriesResponse handleAppendEntries(AppendEntriesRequest request) {
        if (request.getTerm() < currentTerm) {
            return new AppendEntriesResponse(currentTerm, false);
        }

        if (request.getTerm() > currentTerm) {
            stepDown(request.getTerm());
        }

        // Recognize the leader
        if (state == NodeState.CANDIDATE) {
            state = NodeState.FOLLOWER;
        }
        leaderId = request.getLeaderId();
        electionManager.resetElectionTimer();

        // Log consistency check
        if (!logManager.containsMatchingEntry(request.getPrevLogIndex(), request.getPrevLogTerm())) {
            return new AppendEntriesResponse(currentTerm, false);
        }

        // Append new entries
        if (!request.isHeartbeat()) {
            logManager.appendEntries(request.getPrevLogIndex(), request.getEntries());
        }

        // Update commit index from leader
        commitManager.resetOnFollower(request.getLeaderCommit());

        return new AppendEntriesResponse(currentTerm, true);
    }

    // ==================== Client Operation Handlers ====================

    @Override
    public synchronized ClientResponse handleClientPut(String key, String value) {
        if (state != NodeState.LEADER) {
            return buildRedirectResponse();
        }

        StoreOperation op = StoreOperation.put(key, value);
        int index = logManager.appendEntry(currentTerm, op);
        pendingCommitIndex = index;

        // Trigger immediate replication
        heartbeatManager.sendHeartbeatsNow();

        // Wait for commit
        synchronized (commitLock) {
            long deadline = System.currentTimeMillis() + 5000;
            while (commitManager.getCommitIndex() < index && System.currentTimeMillis() < deadline) {
                try {
                    commitLock.wait(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return ClientResponse.error("Interrupted");
                }
            }
        }

        if (commitManager.getCommitIndex() >= index) {
            return ClientResponse.successPut();
        } else {
            return ClientResponse.error("Commit timeout");
        }
    }

    @Override
    public ClientResponse handleClientGet(String key) {
        if (state != NodeState.LEADER) {
            return buildRedirectResponse();
        }
        String value = kvStore.get(key);
        return ClientResponse.success(value);
    }

    // ==================== State Transitions ====================

    public synchronized void becomeLeader() {
        if (state != NodeState.CANDIDATE) return;
        state = NodeState.LEADER;
        leaderId = nodeId;
        System.out.println("[Node " + nodeId + "] Became LEADER in term " + currentTerm);
        heartbeatManager.start();
    }

    public synchronized void stepDown(int newTerm) {
        if (newTerm > currentTerm) {
            currentTerm = newTerm;
            votedFor = -1;
            state = NodeState.FOLLOWER;
            if (heartbeatManager != null) {
                heartbeatManager.stop();
            }
        }
    }

    public void notifyCommit() {
        synchronized (commitLock) {
            commitLock.notifyAll();
        }
    }

    // ==================== Helper Methods ====================

    private ClientResponse buildRedirectResponse() {
        if (leaderId >= 0 && leaderId < config.getClusterSize()) {
            NodeInfo leader = config.getNode(leaderId);
            return ClientResponse.redirect(leaderId, leader.getHost(), leader.getPort());
        }
        return ClientResponse.error("Leader unknown");
    }

    // ==================== Getters ====================

    public int getNodeId() { return nodeId; }
    public NodeState getState() { return state; }
    public void setState(NodeState state) { this.state = state; }
    public int getCurrentTerm() { return currentTerm; }
    public int incrementTerm() { return ++currentTerm; }
    public int getVotedFor() { return votedFor; }
    public void setVotedFor(int votedFor) { this.votedFor = votedFor; }
    public int getLeaderId() { return leaderId; }
    public LogManager getLogManager() { return logManager; }
    public KeyValueStore getKvStore() { return kvStore; }
    public CommitManager getCommitManager() { return commitManager; }
    public ElectionManager getElectionManager() { return electionManager; }
    public HeartbeatManager getHeartbeatManager() { return heartbeatManager; }

    // ==================== Main Entry Point ====================

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: RaftNode <nodeId>");
            System.err.println("  nodeId: 0, 1, or 2");
            System.exit(1);
        }

        int nodeId = Integer.parseInt(args[0]);
        if (nodeId < 0 || nodeId > 2) {
            System.err.println("Invalid nodeId. Must be 0, 1, or 2");
            System.exit(1);
        }

        System.out.println("========================================");
        System.out.println("  Distributed KV Store - Raft Node " + nodeId);
        System.out.println("========================================");

        ClusterConfig config = new ClusterConfig();
        RaftNode node = new RaftNode(nodeId, config);
        node.start();

        // Keep main thread alive
        Thread.currentThread().setUncaughtExceptionHandler((t, e) -> e.printStackTrace());
    }
}
