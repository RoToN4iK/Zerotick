package me.roton.zerotick.vin.decode;

import me.roton.zerotick.vin.Vin;

public record VinDecodeResponse(
    String vin,
    Status status,
    String make,
    String model,
    Integer year,
    String bodyType,
    String engine,
    String fuel,
    String transmission,
    String drive
) {
    public enum Status {
        DECODED,
        PARTIAL,
        UNAVAILABLE
    }

    public static VinDecodeResponse unavailable(Vin vin) {
        return new VinDecodeResponse(vin.value(), Status.UNAVAILABLE, null, null, null, null, null, null, null, null);
    }
}
