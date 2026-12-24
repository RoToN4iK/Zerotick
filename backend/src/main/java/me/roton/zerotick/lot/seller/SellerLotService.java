package me.roton.zerotick.lot.seller;

import me.roton.zerotick.bidding.BidProcessor;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.vehicle.Vehicle;
import me.roton.zerotick.vehicle.VehicleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class SellerLotService {
    private final LotRepository lots;
    private final VehicleRepository vehicles;
    private final BidProcessor processor;

    public SellerLotService(LotRepository lots, VehicleRepository vehicles, BidProcessor processor) {
        this.lots = lots;
        this.vehicles = vehicles;
        this.processor = processor;
    }

    @Transactional(readOnly = true)
    public List<Lot> list(Long sellerId) {
        return lots.findByVehicleSellerIdOrderByIdDesc(sellerId);
    }

    @Transactional
    public Lot create(Long sellerId, CreateLotRequest r) {
        Optional<Vehicle> vehicle = vehicles.findByIdAndSellerId(r.vehicleId(), sellerId);
        if (vehicle.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.VEHICLE_NOT_FOUND, "Vehicle not found");
        }

        if(lots.existsByVehicleIdAndStatusNot(r.vehicleId(), LotStatus.CANCELED)) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.VEHICLE_ALREADY_LISTED, "Vehicle already listed");
        }

        return lots.save(new Lot(vehicle.get(), r.startingBid(), r.reservePrice()));
    }

    @Transactional
    public Lot update(Long sellerId, Long lotId, UpdateLotRequest r) {
        Lot lot = find(sellerId, lotId);

        lot.changePrices(r.startingBid(), r.reservePrice());
        return lot;
    }

    @Transactional
    public Lot moveTo(Long sellerId, Long lotId, LotStatus next) {
        Lot lot = find(sellerId, lotId);

        if (next == LotStatus.CANCELED) {
            processor.release(lot);
        }

        lot.moveTo(next);
        return lot;
    }

    private Lot find(Long sellerId, Long lotId)  {
        Optional<Lot> lot = lots.findByIdAndVehicleSellerId(lotId, sellerId);

        if (lot.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LOT_NOT_FOUND, "Lot not found");
        }

        return lot.get();
    }
}
