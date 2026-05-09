package com.omar.node;

import com.omar.raft.RaftConstants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ClusterConfig {

    private final List<NodeInfo> nodes;

    public ClusterConfig() {
        this.nodes = buildDefaultCluster();
    }

    public ClusterConfig(List<NodeInfo> nodes) {
        this.nodes = Collections.unmodifiableList(new ArrayList<>(nodes));
    }

    private static List<NodeInfo> buildDefaultCluster() {
        List<NodeInfo> list = new ArrayList<>();
        list.add(new NodeInfo(0, RaftConstants.LOCALHOST, RaftConstants.NODE_0_PORT));
        list.add(new NodeInfo(1, RaftConstants.LOCALHOST, RaftConstants.NODE_1_PORT));
        list.add(new NodeInfo(2, RaftConstants.LOCALHOST, RaftConstants.NODE_2_PORT));
        return list;
    }

    public List<NodeInfo> getNodes() {
        return nodes;
    }

    public NodeInfo getNode(int nodeId) {
        return nodes.get(nodeId);
    }

    public List<NodeInfo> getPeers(int nodeId) {
        List<NodeInfo> peers = new ArrayList<>();
        for (NodeInfo node : nodes) {
            if (node.getNodeId() != nodeId) {
                peers.add(node);
            }
        }
        return peers;
    }

    public int getClusterSize() {
        return nodes.size();
    }

    public int getMajority() {
        return (nodes.size() / 2) + 1;
    }
}
