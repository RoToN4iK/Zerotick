package me.roton.zerotick.vin.decode.nhtsa;

import me.roton.zerotick.vin.Vin;
import me.roton.zerotick.vin.decode.VinDecodeResponse;
import me.roton.zerotick.vin.decode.VinDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
@EnableConfigurationProperties(NhtsaProperties.class)
public class NhtsaVinDecoder implements VinDecoder {
    private static final Logger log = LoggerFactory.getLogger(NhtsaVinDecoder.class);

    private final RestClient client;

    public NhtsaVinDecoder(RestClient.Builder builder, NhtsaProperties props) {
        this.client = builder.baseUrl(props.baseUrl()).build();
    }

    @Override
    public VinDecodeResponse decode(Vin vin) {
        try {
            NhtsaResponse response = client.get()
                .uri("/api/vehicles/DecodeVinValues/{vin}?format=json", vin.value())
                .retrieve()
                .body(NhtsaResponse.class);

            if (response == null || response.results() == null || response.results().isEmpty()) {
                return VinDecodeResponse.unavailable(vin);
            }

            return toResponse(vin, response.results().getFirst());
        } catch (RestClientException e) {
            log.warn("NHTSA is unavailable: {}", e.getMessage());
            return VinDecodeResponse.unavailable(vin);
        }
    }

    private static VinDecodeResponse toResponse(Vin vin, NhtsaResponse.Result r) {
        VinDecodeResponse.Status status = "0".equals(r.errorCode())
            ? VinDecodeResponse.Status.DECODED
            : VinDecodeResponse.Status.PARTIAL;

        return new VinDecodeResponse(
            vin.value(),
            status,
            blankToNull(r.make()),
            blankToNull(r.model()),
            r.modelYear(),
            blankToNull(r.bodyClass()),
            engine(r.displacementL(), blankToNull(r.engineCylinders())),
            blankToNull(r.fuelTypePrimary()),
            blankToNull(r.transmissionStyle()),
            blankToNull(r.driveType())
        );
    }

    private static String engine(BigDecimal liters, String cylinders) {
        if (liters == null) {
            return cylinders == null ? null : cylinders + " cyl";
        }

        String displacement = liters.setScale(1, RoundingMode.HALF_UP) + "L";
        return cylinders == null ? displacement : displacement + " " + cylinders + " cyl";
    }

    private static String blankToNull(String value) {
        return StringUtils.hasText(value) ? value : null;
    }
}
