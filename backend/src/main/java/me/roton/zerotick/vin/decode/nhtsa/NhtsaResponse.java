package me.roton.zerotick.vin.decode.nhtsa;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;

record NhtsaResponse(@JsonProperty("Results") List<Result> results) {

    record Result(
        @JsonProperty("Make") String make,
        @JsonProperty("Model") String model,
        @JsonProperty("ModelYear") Integer modelYear,
        @JsonProperty("BodyClass") String bodyClass,
        @JsonProperty("DisplacementL") BigDecimal displacementL,
        @JsonProperty("EngineCylinders") String engineCylinders,
        @JsonProperty("FuelTypePrimary") String fuelTypePrimary,
        @JsonProperty("TransmissionStyle") String transmissionStyle,
        @JsonProperty("DriveType") String driveType,
        @JsonProperty("ErrorCode") String errorCode
    ) {
    }
}
