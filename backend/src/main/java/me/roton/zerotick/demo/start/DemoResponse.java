package me.roton.zerotick.demo.start;

import java.util.List;

public record DemoResponse(String accessToken, long expiresIn, List<Long> laneIds) {
}
