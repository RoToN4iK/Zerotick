package me.roton.zerotick.demo.start;

import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.vehicle.Vehicle;
import me.roton.zerotick.vehicle.VehicleRepository;
import me.roton.zerotick.vehicle.photo.VehiclePhoto;
import me.roton.zerotick.vehicle.photo.VehiclePhotoRepository;
import me.roton.zerotick.yard.Yard;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@Component
public class DemoCars {
    private static final BigDecimal RESERVE = new BigDecimal("1.5");

    private final LotRepository lots;
    private final VehicleRepository vehicles;
    private final VehiclePhotoRepository photos;

    public DemoCars(LotRepository lots, VehicleRepository vehicles, VehiclePhotoRepository photos) {
        this.lots = lots;
        this.vehicles = vehicles;
        this.photos = photos;
    }

    @Transactional
    public List<Lot> take(Long demoId, Yard yard, int count) {
        List<Lot> demoLots = lots.findDemoOriginals();
        Collections.shuffle(demoLots);

        return demoLots.stream()
            .limit(count)
            .map(original -> copy(original, demoId, yard))
            .toList();
    }

    private Lot copy(Lot original, Long demoId, Yard yard) {
        Vehicle car = original.getVehicle();
        Vehicle copy = vehicles.save(car.copy(DemoVin.like(car.getVin()), yard, demoId));
        copyPhotos(car.getId(), copy.getId());

        BigDecimal startingBid = original.getStartingBid();
        return lots.save(new Lot(copy, startingBid, startingBid.multiply(RESERVE)));
    }

    private void copyPhotos(Long originalId, Long copyId) {
        List<VehiclePhoto> photos = this.photos.findByVehicleIdOrderByPosition(originalId);
        for (VehiclePhoto photo : photos) {
            this.photos.save(new VehiclePhoto(copyId, photo.getObjectKey(), photo.getSmallKey(), photo.getPosition()));
        }
    }
}
