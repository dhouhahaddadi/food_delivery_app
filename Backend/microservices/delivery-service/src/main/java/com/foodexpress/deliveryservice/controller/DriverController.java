package com.foodexpress.deliveryservice.controller;

import com.foodexpress.deliveryservice.dto.DriverAvailabilityRequest;
import com.foodexpress.deliveryservice.dto.DriverRequest;
import com.foodexpress.deliveryservice.dto.DriverResponse;
import com.foodexpress.deliveryservice.dto.LocationRequest;
import com.foodexpress.deliveryservice.service.DeliveryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/deliveries/drivers")
public class DriverController {

    private final DeliveryService service;

    public DriverController(DeliveryService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DriverResponse create(@Valid @RequestBody DriverRequest request) {
        return service.createDriver(request);
    }

    @GetMapping
    public List<DriverResponse> list(@RequestParam(required = false) Boolean available) {
        return service.listDrivers(available);
    }

    @GetMapping("/{id}")
    public DriverResponse get(@PathVariable Long id) {
        return service.getDriver(id);
    }

    @PatchMapping("/{id}/availability")
    public DriverResponse updateAvailability(@PathVariable Long id,
                                             @Valid @RequestBody DriverAvailabilityRequest request) {
        return service.updateAvailability(id, request.available());
    }

    @PutMapping("/{id}/location")
    public DriverResponse updateLocation(@PathVariable Long id, @Valid @RequestBody LocationRequest request) {
        return service.updateLocation(id, request);
    }
}
