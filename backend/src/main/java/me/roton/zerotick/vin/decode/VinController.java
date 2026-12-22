package me.roton.zerotick.vin.decode;

import me.roton.zerotick.vin.Vin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class VinController {
    private final VinDecoder vinDecoder;

    public VinController(VinDecoder vinDecoder) {
        this.vinDecoder = vinDecoder;
    }

    @GetMapping("/api/seller/vin/{vin}")
    VinDecodeResponse decode(@PathVariable String vin) {
        return vinDecoder.decode(Vin.parse(vin));
    }
}
