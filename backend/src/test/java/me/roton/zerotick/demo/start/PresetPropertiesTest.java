package me.roton.zerotick.demo.start;

import me.roton.zerotick.demo.bot.BotProperties;
import me.roton.zerotick.demo.bot.BotProperties.Bot;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PresetPropertiesTest {
    @Test
    void everyPresetCanBeStarted() {
        new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(Config.class)
            .run(context -> {
                List<String> bots = context.getBean(BotProperties.class).bots().stream().map(Bot::name).toList();

                assertThat(context.getBean(PresetProperties.class).presets()).hasSize(3).allSatisfy(preset -> {
                    assertThat(preset.name()).isNotBlank();
                    assertThat(preset.lanes()).isBetween(1, 3);
                    assertThat(preset.cars()).isBetween(1, 5);
                    assertThat(preset.bots()).isNotEmpty().doesNotHaveDuplicates().isSubsetOf(bots);
                });
            });
    }

    @EnableConfigurationProperties({BotProperties.class, PresetProperties.class})
    static class Config {
    }
}
