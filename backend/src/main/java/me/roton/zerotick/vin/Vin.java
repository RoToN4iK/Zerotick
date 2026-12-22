package me.roton.zerotick.vin;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import org.springframework.http.HttpStatus;

import java.util.Locale;

public record Vin(String value) {
    private static final String LETTERS = "0123456789.ABCDEFGH..JKLMN.P.R..STUVWXYZ";
    private static final int[] WEIGHTS = {8, 7, 6, 5, 4, 3, 2, 10, 0, 9, 8, 7, 6, 5, 4, 3, 2};

    public static Vin parse(String raw) {
        String vin = raw.strip().toUpperCase(Locale.ROOT);

        if (!vin.matches("[A-HJ-NPR-Z0-9]{17}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_VIN, "Invalid VIN");
        }

        char first = vin.charAt(0);
        boolean northAmerican = first >= '1' && first <= '5';

        if (northAmerican && vin.charAt(8) != checkDigit(vin)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_VIN, "VIN check digit is wrong");
        }

        return new Vin(vin);
    }

    private static char checkDigit(String vin) {
        int sum = 0;
        for (int i = 0; i < vin.length(); i++) {
            sum += LETTERS.indexOf(vin.charAt(i)) % 10 * WEIGHTS[i];
        }

        int remainder = sum % 11;
        return remainder == 10 ? 'X' : (char) ('0' + remainder);
    }
}
