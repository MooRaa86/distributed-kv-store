package com.omar.node;

import com.omar.raft.RequestVoteRequest;
import com.omar.raft.RequestVoteResponse;
import com.omar.raft.RaftConstants;
import com.omar.rmi.RaftRemote;
import com.omar.util.ThreadUtil;
import com.omar.util.TimerUtil;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class ElectionManager {

    private final RaftNode node;
    private final ClusterConfig config;
    private final ScheduledExecutorService scheduler;
    private ScheduledFuture<?> electionTimer;
    private final AtomicInteger votesReceived = new AtomicInteger(0);

    public ElectionManager(RaftNode node, ClusterConfig config) {
        this.node = node;
        this.config = config;
        this.scheduler = ThreadUtil.newSingleThreadScheduledExecutor("election-" + node.getNodeId());
    }

    public void startElectionTimer() {
        resetElectionTimer();
    }

    public void stop() {
        if (electionTimer != null) electionTimer.cancel(false);
        scheduler.shutdownNow();
    }

    public void resetElectionTimer() {
        if (electionTimer != null) electionTimer.cancel(false);
        int timeout = TimerUtil.randomElectionTimeout();
        electionTimer = scheduler.schedule(this::onElectionTimeout, timeout, TimeUnit.MILLISECONDS);
    }

    private void onElectionTimeout() {
        if (node.getState() == NodeState.LEADER) {
            resetElectionTimer();
            return;
        }
        startElection();
    }

    private void startElection() {
        node.setState(NodeState.CANDIDATE);
        int term = node.incrementTerm();
        node.setVotedFor(node.getNodeId());
        votesReceived.set(1);

        RequestVoteRequest request = new RequestVoteRequest(
                term, node.getNodeId(),
                node.getLogManager().getLastLogIndex(),
                node.getLogManager().getLastLogTerm()
        );

        for (NodeInfo peer : config.getPeers(node.getNodeId())) {
            new Thread(() -> {
                try {
                    Registry registry = LocateRegistry.getRegistry(peer.getHost(), peer.getPort());
                    RaftRemote remote = (RaftRemote) registry.lookup(RaftConstants.RMI_SERVICE_NAME);
                    RequestVoteResponse response = remote.requestVote(request);
                    handleVoteResponse(response);
                } catch (Exception e) {
                    // Peer unreachable, ignore
                }
            }).start();
        }

        resetElectionTimer();
    }

    private synchronized void handleVoteResponse(RequestVoteResponse response) {
        if (node.getState() != NodeState.CANDIDATE) return;

        if (response.getTerm() > node.getCurrentTerm()) {
            node.stepDown(response.getTerm());
            return;
        }

        if (response.isVoteGranted()) {
            int votes = votesReceived.incrementAndGet();
            if (votes >= RaftConstants.MAJORITY) {
                node.becomeLeader();
            }
        }
    }

    public int getVotesReceived() {
        return votesReceived.get();
    }
}
