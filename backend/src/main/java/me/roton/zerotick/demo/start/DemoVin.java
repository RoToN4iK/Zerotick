package me.roton.zerotick.demo.start;

import java.util.Locale;
import java.util.UUID;

final class DemoVin {
    private DemoVin() {
    }

    static String like(String vin) {
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 11);

        return vin.substring(0, 3) + "DEM" + random.toUpperCase(Locale.ROOT);
    }
}
