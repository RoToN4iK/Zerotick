package me.roton.zerotick.yard;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class YardService {
    private final YardRepository yards;

    public YardService(YardRepository yards) {
        this.yards = yards;
    }

    @Transactional(readOnly = true)
    public List<Yard> list() {
        return yards.findAllByOrderByName();
    }

    @Transactional
    public Yard create(String name, String city, String country) {
        return yards.save(new Yard(name, city, country));
    }

    @Transactional
    public Yard update(Long id, String name, String city, String country) {
        Yard yard = find(id);

        yard.update(name, city, country);
        return yard;
    }

    @Transactional
    public void delete(Long id) {
        yards.delete(find(id));
    }

    private Yard find(Long id) {
        Optional<Yard> yard = yards.findById(id);

        if (yard.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.YARD_NOT_FOUND, "Yard not found");
        }

        return yard.get();
    }
}
