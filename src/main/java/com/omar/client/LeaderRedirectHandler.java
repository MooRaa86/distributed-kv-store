package com.omar.client;

import com.omar.raft.ClientResponse;
import com.omar.raft.RaftConstants;
import com.omar.rmi.RaftRemote;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class LeaderRedirectHandler {

    private int currentLeaderId = -1;
    private String leaderHost;
    private int leaderPort;

    public RaftRemote connectToLeader() throws Exception {
        // Try known leader first
        if (currentLeaderId >= 0) {
            try {
                Registry registry = LocateRegistry.getRegistry(leaderHost, leaderPort);
                RaftRemote remote = (RaftRemote) registry.lookup(RaftConstants.RMI_SERVICE_NAME);
                return remote;
            } catch (Exception e) {
                currentLeaderId = -1;
            }
        }

        // Discover leader by trying all nodes
        for (int i = 0; i < RaftConstants.CLUSTER_SIZE; i++) {
            try {
                int port = getNodePort(i);
                Registry registry = LocateRegistry.getRegistry(RaftConstants.LOCALHOST, port);
                RaftRemote remote = (RaftRemote) registry.lookup(RaftConstants.RMI_SERVICE_NAME);

                // Try a GET to see if this node is the leader
                ClientResponse testResp = remote.clientGet("__probe__");
                if (testResp.isSuccess()) {
                    currentLeaderId = i;
                    leaderHost = RaftConstants.LOCALHOST;
                    leaderPort = port;
                    return remote;
                }
                if (testResp.isRedirect()) {
                    currentLeaderId = testResp.getLeaderId();
                    leaderHost = testResp.getLeaderHost();
                    leaderPort = testResp.getLeaderPort();
                    Registry leaderRegistry = LocateRegistry.getRegistry(leaderHost, leaderPort);
                    return (RaftRemote) leaderRegistry.lookup(RaftConstants.RMI_SERVICE_NAME);
                }
            } catch (Exception e) {
                // Node unreachable, try next
            }
        }
        throw new RuntimeException("No leader found in cluster");
    }

    public ClientResponse executeWithRedirect(RaftOperation operation) throws Exception {
        int retries = 3;
        while (retries-- > 0) {
            try {
                RaftRemote leader = connectToLeader();
                ClientResponse response = operation.execute(leader);
                if (response.isRedirect()) {
                    updateLeader(response);
                    continue;
                }
                return response;
            } catch (Exception e) {
                currentLeaderId = -1;
                Thread.sleep(500);
            }
        }
        return ClientResponse.error("Failed after retries");
    }

    public void updateLeader(ClientResponse response) {
        if (response.isRedirect()) {
            currentLeaderId = response.getLeaderId();
            leaderHost = response.getLeaderHost();
            leaderPort = response.getLeaderPort();
        }
    }

    private int getNodePort(int nodeId) {
        return switch (nodeId) {
            case 0 -> RaftConstants.NODE_0_PORT;
            case 1 -> RaftConstants.NODE_1_PORT;
            case 2 -> RaftConstants.NODE_2_PORT;
            default -> throw new IllegalArgumentException("Invalid node ID: " + nodeId);
        };
    }

    @FunctionalInterface
    public interface RaftOperation {
        ClientResponse execute(RaftRemote remote) throws Exception;
    }
}
