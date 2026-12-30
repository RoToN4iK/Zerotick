package me.roton.zerotick.common.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import me.roton.zerotick.common.error.ApiException;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class MeasuredAspect {
    private final MeterRegistry metrics;

    public MeasuredAspect(MeterRegistry metrics) {
        this.metrics = metrics;
    }

    @Around("@annotation(measured)")
    Object measure(ProceedingJoinPoint call, Measured measured) throws Throwable {
        Timer.Sample stopwatch = Timer.start(metrics);
        String result = "SUCCESS";

        try {
            return call.proceed();
        } catch (ApiException e) {
            result = e.getCode().name();
            throw e;
        } catch (Throwable e) {
            result = "ERROR";
            throw e;
        } finally {
            stopwatch.stop(metrics.timer(measured.value(), "result", result));
        }
    }
}
