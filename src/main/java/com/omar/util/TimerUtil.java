package com.omar.util;

import com.omar.raft.RaftConstants;

import java.util.Random;

public final class TimerUtil {

    private static final Random RANDOM = new Random();

    private TimerUtil() {}

    public static int randomElectionTimeout() {
        return RaftConstants.ELECTION_TIMEOUT_MIN_MS +
                RANDOM.nextInt(RaftConstants.ELECTION_TIMEOUT_MAX_MS - RaftConstants.ELECTION_TIMEOUT_MIN_MS);
    }
}
