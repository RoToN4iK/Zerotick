package me.roton.zerotick.common.metrics;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.http.HttpStatus;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MeasuredAspectTest {
    private final SimpleMeterRegistry metrics = new SimpleMeterRegistry();
    private final Shop shop = measured(new Shop());

    @Test
    void successIsTimed() {
        assertThat(shop.buy("bread")).isEqualTo("bread");
        assertThat(shop.buy("milk")).isEqualTo("milk");

        assertThat(purchases("SUCCESS").count()).isEqualTo(2);
        assertThat(purchases("SUCCESS").totalTime(TimeUnit.MILLISECONDS)).isGreaterThanOrEqualTo(40);
        assertThat(metrics.getMeters()).hasSize(1);
    }

    @Test
    void refusalIsCountedByItsCode() {
        assertThatThrownBy(() -> shop.buy("nothing"))
            .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.BID_TOO_LOW));

        assertThat(purchases("BID_TOO_LOW").count()).isEqualTo(1);
        assertThat(metrics.getMeters()).hasSize(1);
    }

    @Test
    void unexpectedErrorIsCountedToo() {
        assertThatThrownBy(() -> shop.buy(null)).isInstanceOf(IllegalStateException.class).hasMessage("The shop is on fire");

        assertThat(purchases("ERROR").count()).isEqualTo(1);
        assertThat(metrics.getMeters()).hasSize(1);
    }

    @Test
    void otherMethodsAreLeftAlone() {
        assertThat(shop.look()).isEqualTo("just looking");
        assertThat(metrics.getMeters()).isEmpty();
    }

    private Timer purchases(String result) {
        return metrics.get("shop.purchases").tag("result", result).timer();
    }

    private Shop measured(Shop target) {
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(new MeasuredAspect(metrics));
        return factory.getProxy();
    }

    static class Shop {
        @Measured("shop.purchases")
        public String buy(String thing) {
            if (thing == null) {
                throw new IllegalStateException("The shop is on fire");
            }
            if (thing.equals("nothing")) {
                throw new ApiException(HttpStatus.CONFLICT, ErrorCode.BID_TOO_LOW, "Bid is too low");
            }
            pause();
            return thing;
        }

        public String look() {
            return "just looking";
        }

        private static void pause() {
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
