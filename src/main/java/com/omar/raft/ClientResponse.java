package com.omar.raft;

import java.io.Serializable;

public class ClientResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    private final boolean success;
    private final String value;
    private final int leaderId;
    private final String leaderHost;
    private final int leaderPort;
    private final String message;

    private ClientResponse(boolean success, String value, int leaderId,
                           String leaderHost, int leaderPort, String message) {
        this.success = success;
        this.value = value;
        this.leaderId = leaderId;
        this.leaderHost = leaderHost;
        this.leaderPort = leaderPort;
        this.message = message;
    }

    public static ClientResponse success(String value) {
        return new ClientResponse(true, value, -1, null, -1, "OK");
    }

    public static ClientResponse successPut() {
        return new ClientResponse(true, null, -1, null, -1, "PUT committed");
    }

    public static ClientResponse redirect(int leaderId, String leaderHost, int leaderPort) {
        return new ClientResponse(false, null, leaderId, leaderHost, leaderPort,
                "Not leader, redirect to node " + leaderId);
    }

    public static ClientResponse error(String message) {
        return new ClientResponse(false, null, -1, null, -1, message);
    }

    public boolean isSuccess() { return success; }
    public String getValue() { return value; }
    public int getLeaderId() { return leaderId; }
    public String getLeaderHost() { return leaderHost; }
    public int getLeaderPort() { return leaderPort; }
    public String getMessage() { return message; }
    public boolean isRedirect() { return leaderId >= 0; }

    @Override
    public String toString() {
        if (success) {
            return "ClientResponse{success=true, value='" + value + "'}";
        }
        return "ClientResponse{success=false, redirectTo=" + leaderId + ", msg=" + message + "}";
    }
}
