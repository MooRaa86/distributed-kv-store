package com.omar.rmi;

import com.omar.raft.AppendEntriesRequest;
import com.omar.raft.AppendEntriesResponse;
import com.omar.raft.ClientResponse;
import com.omar.raft.RequestVoteRequest;
import com.omar.raft.RequestVoteResponse;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface RaftRemote extends Remote {

    RequestVoteResponse requestVote(RequestVoteRequest request) throws RemoteException;

    AppendEntriesResponse appendEntries(AppendEntriesRequest request) throws RemoteException;

    ClientResponse clientPut(String key, String value) throws RemoteException;

    ClientResponse clientGet(String key) throws RemoteException;
}
