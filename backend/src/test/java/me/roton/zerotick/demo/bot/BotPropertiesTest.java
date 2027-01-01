package me.roton.zerotick.demo.bot;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class BotPropertiesTest {
    @Test
    void everyBotIsFullyDescribed() {
        new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(Config.class)
            .run(context -> assertThat(context.getBean(BotProperties.class).bots())
                .hasSize(4)
                .allSatisfy(bot -> assertThat(bot).hasNoNullFieldsOrProperties())
                .anySatisfy(bot -> assertThat(bot.loves()).contains("PORSCHE")));
    }

    @EnableConfigurationProperties(BotProperties.class)
    static class Config { }
}
