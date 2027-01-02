package me.roton.zerotick.demo.start;

import me.roton.zerotick.demo.start.PresetProperties.Preset;

import java.util.List;
import java.util.Set;

public record DemoOptions(List<Preset> presets, List<BotOption> bots) {
    public record BotOption(String name, Set<String> loves) {
    }
}
