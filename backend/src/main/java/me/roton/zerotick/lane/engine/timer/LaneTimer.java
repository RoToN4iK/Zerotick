package me.roton.zerotick.lane.engine.timer;

import java.time.Duration;

public interface LaneTimer {
    void schedule(Duration delay, Runnable task);
}
