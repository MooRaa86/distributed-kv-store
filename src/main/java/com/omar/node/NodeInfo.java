package com.omar.node;

import java.io.Serializable;

public class NodeInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int nodeId;
    private final String host;
    private final int port;

    public NodeInfo(int nodeId, String host, int port) {
        this.nodeId = nodeId;
        this.host = host;
        this.port = port;
    }

    public int getNodeId() { return nodeId; }
    public String getHost() { return host; }
    public int getPort() { return port; }

    public String getRmiUrl() {
        return "rmi://" + host + ":" + port + "/RaftRemote";
    }

    @Override
    public String toString() {
        return "NodeInfo{id=" + nodeId + ", " + host + ":" + port + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof NodeInfo)) return false;
        return nodeId == ((NodeInfo) o).nodeId;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(nodeId);
    }
}
