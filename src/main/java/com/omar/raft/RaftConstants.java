package com.omar.raft;

public final class RaftConstants {

    private RaftConstants() {}

    public static final int CLUSTER_SIZE = 3;
    public static final int MAJORITY = (CLUSTER_SIZE / 2) + 1;

    public static final int HEARTBEAT_INTERVAL_MS = 50;

    public static final int ELECTION_TIMEOUT_MIN_MS = 150;
    public static final int ELECTION_TIMEOUT_MAX_MS = 300;

    public static final String RMI_SERVICE_NAME = "RaftRemote";
    public static final String LOCALHOST = "127.0.0.1";

    public static final int NODE_0_PORT = 1100;
    public static final int NODE_1_PORT = 1200;
    public static final int NODE_2_PORT = 1300;
}
