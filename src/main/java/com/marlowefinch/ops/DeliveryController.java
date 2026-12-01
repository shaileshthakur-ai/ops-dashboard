package com.marlowefinch.ops;

import java.time.Clock;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DeliveryController {

    static final int DEFAULT_LIMIT = 20;

    private final DashboardRepository repository;
    private final Clock clock;

    public DeliveryController(DashboardRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @GetMapping("/api/deliveries/on-time")
    public List<CarrierOnTime> onTime(@RequestParam(required = false) String from,
                                      @RequestParam(required = false) String to) {
        QueryValidator check = new QueryValidator(clock);
        DateRange range = check.dateRange(from, to);
        check.throwIfInvalid();
        return repository.onTimeByCarrier(range);
    }

    @GetMapping("/api/deliveries/late")
    public List<LateDelivery> late(@RequestParam(required = false) String from,
                                   @RequestParam(required = false) String to,
                                   @RequestParam(required = false) String limit) {
        QueryValidator check = new QueryValidator(clock);
        DateRange range = check.dateRange(from, to);
        int size = check.limit(limit, DEFAULT_LIMIT);
        check.throwIfInvalid();
        return repository.lateDeliveries(range, size);
    }
}
