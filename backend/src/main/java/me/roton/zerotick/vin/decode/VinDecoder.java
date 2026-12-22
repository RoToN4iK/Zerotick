package me.roton.zerotick.vin.decode;

import me.roton.zerotick.vin.Vin;

public interface VinDecoder {
    VinDecodeResponse decode(Vin vin);
}
