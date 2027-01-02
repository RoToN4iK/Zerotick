package me.roton.zerotick.demo.start;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties("zerotick.demo")
public record PresetProperties(int maxRunning, List<Preset> presets) {
    public record Preset(String name, int lanes, int cars, List<String> bots) {
    }
}
