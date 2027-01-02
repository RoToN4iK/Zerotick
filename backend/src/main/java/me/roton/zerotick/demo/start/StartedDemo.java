package me.roton.zerotick.demo.start;

import me.roton.zerotick.lane.Lane;
import me.roton.zerotick.user.User;

import java.util.List;

public record StartedDemo(User guest, List<Lane> lanes) {
}
