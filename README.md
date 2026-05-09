# Distributed Key-Value Store with Raft Consensus & Java RMI

## 1. Overview

A distributed key-value store that uses the **Raft consensus algorithm** to ensure strong consistency across a 3-node cluster. Communication between nodes is handled via **Java RMI**.

The store supports two operations:
- **PUT(key, value)** — stores or updates a value
- **GET(key)** — retrieves a value by key

All write operations go through Raft consensus before being applied, guaranteeing that every node holds the same data.

---

## 2. Architecture

```
┌─────────────┐
│   Client     │  CLI interface (PUT/GET)
└──────┬──────┘
       │ Java RMI
       ▼
┌──────────────────────────────────────────────┐
│              Raft Cluster (3 nodes)           │
│                                               │
│  ┌─────────┐  ┌─────────┐  ┌─────────┐      │
│  │ Node 0  │  │ Node 1  │  │ Node 2  │      │
│  │ :1100   │  │ :1200   │  │ :1300   │      │
│  │         │◄─┤         ├─►│         │      │
│  │ Leader /│  │Follower/│  │Follower/│      │
│  │Candidate│  │Candidate│  │Candidate│      │
│  └─────────┘  └─────────┘  └─────────┘      │
└──────────────────────────────────────────────┘
```

---

## 3. Project Structure

```
src/main/java/com/omar/
│
├── client/
│   ├── ClientApp.java              # Interactive CLI client
│   └── LeaderRedirectHandler.java  # Auto-redirect to leader on requests
│
├── node/
│   ├── RaftNode.java               # Central node class (state, RPC handlers, main)
│   ├── NodeState.java              # Enum: FOLLOWER, CANDIDATE, LEADER
│   ├── NodeInfo.java               # Node identity (id, host, port)
│   ├── ElectionManager.java        # Leader election logic & timer
│   ├── HeartbeatManager.java       # Heartbeat sending & log replication
│   └── ClusterConfig.java          # Cluster configuration (3 nodes)
│
├── rmi/
│   ├── RaftRemote.java             # RMI interface (Remote)
│   └── RaftRemoteImpl.java         # RMI implementation (UnicastRemoteObject)
│
├── log/
│   ├── LogEntry.java               # Single log entry (term, index, operation)
│   ├── LogManager.java             # Log storage & consistency management
│   └── CommitManager.java          # Commit index & applying entries to KV store
│
├── store/
│   ├── KeyValueStore.java          # In-memory ConcurrentHashMap store
│   └── StoreOperation.java         # PUT/GET operation representation
│
├── raft/
│   ├── RaftConstants.java          # Protocol constants (timeouts, ports)
│   ├── RequestVoteRequest.java     # Election RPC request
│   ├── RequestVoteResponse.java    # Election RPC response
│   ├── AppendEntriesRequest.java   # Replication/heartbeat RPC request
│   ├── AppendEntriesResponse.java  # Replication/heartbeat RPC response
│   └── ClientResponse.java         # Response to client operations
│
└── util/
    ├── TimerUtil.java              # Random election timeout generator
    └── ThreadUtil.java             # Daemon thread factory utilities
```

---

## 4. Raft Algorithm Implementation

### 4.1 Node States

Each node is always in one of three states:

| State | Description |
|---|---|
| **FOLLOWER** | Responds to RPCs from leader/candidate. Resets election timer on heartbeat. |
| **CANDIDATE** | Starts election when timeout expires. Requests votes from peers. |
| **LEADER** | Sends heartbeats every 50ms. Handles client requests. Replicates log entries. |

### 4.2 Leader Election

1. Follower's election timer expires (random 150–300ms) → becomes **Candidate**
2. Candidate increments term, votes for itself
3. Sends `RequestVote` RMI call to all peers
4. If **majority (2/3)** votes granted → becomes **Leader**
5. Leader immediately starts sending heartbeats every 50ms
6. If split vote (no majority) → new election after another random timeout

**Log comparison rule**: A candidate's log must be at least as up-to-date as a voter's log to receive a vote. "Up-to-date" means:
- Higher last log term wins
- If terms equal, longer log wins

### 4.3 Heartbeats

- Leader sends `AppendEntries` (empty entries) to every follower every **50ms**
- Follower receiving heartbeat resets its election timer
- If a follower doesn't receive a heartbeat within its timeout, it starts a new election

### 4.4 Log Replication

When the leader receives a **PUT** from a client:

1. Leader appends the operation to its own log
2. Sends the entry to all followers via `AppendEntries`
3. Once a **majority** acknowledges → leader **commits** the entry
4. Leader applies the operation to its in-memory KV store
5. Leader replies **success** to the client

**GET** operations are served directly by the leader from its committed state (no log replication needed).

### 4.5 Log Consistency

- `AppendEntries` includes `prevLogIndex` and `prevLogTerm`
- Follower checks if its log matches at `prevLogIndex`/`prevLogTerm`
- If mismatch → follower rejects, leader decrements `nextIndex` and retries
- This ensures logs converge over time

### 4.6 Commit Advancement

- Leader tracks `matchIndex[]` for each follower
- An entry is committed when replicated on a majority of nodes
- Only entries from the **current term** can be committed by counting replications
- Once a new entry is committed, all previous entries are indirectly committed

---

## 5. RMI Interface

```java
public interface RaftRemote extends Remote {
    RequestVoteResponse requestVote(RequestVoteRequest request);
    AppendEntriesResponse appendEntries(AppendEntriesRequest request);
    ClientResponse clientPut(String key, String value);
    ClientResponse clientGet(String key);
}
```

| Method | Called By | Purpose |
|---|---|---|
| `requestVote` | Candidate → All | Request vote during election |
| `appendEntries` | Leader → Followers | Heartbeat + log replication |
| `clientPut` | Client → Leader | Store a key-value pair |
| `clientGet` | Client → Leader | Retrieve a value |

---

## 6. Client Redirect Mechanism

When a client sends a request to a non-leader node:
1. The node returns a `ClientResponse` with `redirect = true` and the leader's address
2. `LeaderRedirectHandler` automatically reconnects to the leader
3. If the leader is unknown, the client probes all nodes to discover the leader
4. Up to 3 retries with 500ms delay between attempts

---

## 7. Configuration Constants

| Constant | Value | Description |
|---|---|---|
| `CLUSTER_SIZE` | 3 | Number of nodes |
| `MAJORITY` | 2 | Quorum size |
| `HEARTBEAT_INTERVAL_MS` | 50 | Leader heartbeat interval |
| `ELECTION_TIMEOUT_MIN_MS` | 150 | Min election timeout |
| `ELECTION_TIMEOUT_MAX_MS` | 300 | Max election timeout |
| `NODE_0_PORT` | 1100 | RMI port for Node 0 |
| `NODE_1_PORT` | 1200 | RMI port for Node 1 |
| `NODE_2_PORT` | 1300 | RMI port for Node 2 |

---

## 8. How to Run

### Prerequisites
- Java 17+
- Maven 3.6+

### Build
```bash
mvn clean compile
```

### Start the Cluster (3 terminals)

```bash
# Terminal 1 - Node 0
java -cp target/classes com.omar.node.RaftNode 0

# Terminal 2 - Node 1
java -cp target/classes com.omar.node.RaftNode 1

# Terminal 3 - Node 2
java -cp target/classes com.omar.node.RaftNode 2
```

### Start the Client (4th terminal)

```bash
java -cp target/classes com.omar.client.ClientApp
```

### Client Commands

```
> PUT name Omar
OK: PUT committed

> PUT city Cairo
OK: PUT committed

> GET name
OK: Omar

> GET city
OK: Cairo

> GET unknown
OK: (null)

> EXIT
Bye!
```

---

## 9. Key Design Decisions

- **In-memory storage**: Uses `ConcurrentHashMap` — data is not persisted across restarts
- **1-based log indexing**: Index 0 is a sentinel entry (term 0, null operation) to simplify boundary checks
- **Synchronized RPC handlers**: All Raft state mutations are `synchronized` to prevent race conditions
- **Daemon threads**: All timer and worker threads are daemon threads — JVM exits when main thread stops
- **Blocking PUT**: Client PUT blocks until the entry is committed (with 5-second timeout)
- **Non-blocking GET**: Client GET returns immediately from the leader's committed store
- **Random election timeout**: Prevents split votes by giving each node a different timeout window
