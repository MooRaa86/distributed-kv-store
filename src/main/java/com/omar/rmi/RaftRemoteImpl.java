package com.omar.rmi;

import com.omar.raft.AppendEntriesRequest;
import com.omar.raft.AppendEntriesResponse;
import com.omar.raft.ClientResponse;
import com.omar.raft.RequestVoteRequest;
import com.omar.raft.RequestVoteResponse;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;

public class RaftRemoteImpl extends UnicastRemoteObject implements RaftRemote {

    private static final long serialVersionUID = 1L;
    private final RaftNodeHandler handler;

    public interface RaftNodeHandler {
        RequestVoteResponse handleRequestVote(RequestVoteRequest request);
        AppendEntriesResponse handleAppendEntries(AppendEntriesRequest request);
        ClientResponse handleClientPut(String key, String value);
        ClientResponse handleClientGet(String key);
    }

    public RaftRemoteImpl(RaftNodeHandler handler) throws RemoteException {
        this.handler = handler;
    }

    @Override
    public RequestVoteResponse requestVote(RequestVoteRequest request) throws RemoteException {
        return handler.handleRequestVote(request);
    }

    @Override
    public AppendEntriesResponse appendEntries(AppendEntriesRequest request) throws RemoteException {
        return handler.handleAppendEntries(request);
    }

    @Override
    public ClientResponse clientPut(String key, String value) throws RemoteException {
        return handler.handleClientPut(key, value);
    }

    @Override
    public ClientResponse clientGet(String key) throws RemoteException {
        return handler.handleClientGet(key);
    }
}
