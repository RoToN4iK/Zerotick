package me.roton.zerotick.vehicle.seller;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.vehicle.Vehicle;
import me.roton.zerotick.vehicle.VehicleRepository;
import me.roton.zerotick.vin.Vin;
import me.roton.zerotick.yard.Yard;
import me.roton.zerotick.yard.YardService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class VehicleService {
    private final VehicleRepository vehicles;
    private final YardService yardService;

    public VehicleService(VehicleRepository vehicles, YardService yardService) {
        this.vehicles = vehicles;
        this.yardService = yardService;
    }

    @Transactional
    public Vehicle create(Long sellerId, VehicleRequest r) {
        Vin vin = Vin.parse(r.vin());

        if (vehicles.existsByVin(vin.value())) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.VIN_ALREADY_EXISTS, "Vin already exists");
        }

        Yard yard = yardService.find(r.yardId());

        String make = r.make().strip().toUpperCase(Locale.ROOT);
        String model = r.model().strip();

        return vehicles.save( new Vehicle(
            sellerId,
            vin.value(),
            make,
            model,
            r.year(),
            r.bodyType(),
            r.engine(),
            r.fuel(),
            r.transmission(),
            r.drive(),
            r.odometerKm(),
            r.primaryDamage(),
            r.secondaryDamage(),
            r.titleType(),
            r.hasKeys(),
            r.runAndDrive(),
            yard
        ));
    }

    @Transactional(readOnly = true)
    public List<Vehicle> list(Long sellerId) {
        return vehicles.findBySellerIdOrderByIdDesc(sellerId);
    }
}
