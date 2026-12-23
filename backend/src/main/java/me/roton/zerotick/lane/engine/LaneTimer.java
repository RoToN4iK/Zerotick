package me.roton.zerotick.lane.engine;

import java.time.Duration;

public interface LaneTimer {
    void schedule(Duration delay, Runnable task);
}
