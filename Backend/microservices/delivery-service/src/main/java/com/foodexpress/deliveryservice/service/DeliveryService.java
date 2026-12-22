package com.foodexpress.deliveryservice.service;

import com.foodexpress.deliveryservice.dto.*;
import com.foodexpress.deliveryservice.entity.Delivery;
import com.foodexpress.deliveryservice.entity.DeliveryStatus;
import com.foodexpress.deliveryservice.entity.DeliveryStatusHistory;
import com.foodexpress.deliveryservice.entity.Driver;
import com.foodexpress.deliveryservice.exception.ConflictException;
import com.foodexpress.deliveryservice.exception.NotFoundException;
import com.foodexpress.deliveryservice.messaging.DeliveryEventPublisher;
import com.foodexpress.deliveryservice.repository.DeliveryRepository;
import com.foodexpress.deliveryservice.repository.DeliveryStatusHistoryRepository;
import com.foodexpress.deliveryservice.repository.DriverRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class DeliveryService {

    /** Transitions autorisées du cycle de vie d'une livraison. */
    private static final Map<DeliveryStatus, Set<DeliveryStatus>> TRANSITIONS = Map.of(
            DeliveryStatus.PENDING, Set.of(DeliveryStatus.ASSIGNED, DeliveryStatus.CANCELLED),
            DeliveryStatus.ASSIGNED, Set.of(DeliveryStatus.PICKED_UP, DeliveryStatus.CANCELLED),
            DeliveryStatus.PICKED_UP, Set.of(DeliveryStatus.ON_THE_WAY, DeliveryStatus.CANCELLED),
            DeliveryStatus.ON_THE_WAY, Set.of(DeliveryStatus.DELIVERED, DeliveryStatus.CANCELLED),
            DeliveryStatus.DELIVERED, Set.of(),
            DeliveryStatus.CANCELLED, Set.of());

    /** Statuts pendant lesquels le livreur est occupé. */
    private static final Set<DeliveryStatus> ACTIVE =
            Set.of(DeliveryStatus.ASSIGNED, DeliveryStatus.PICKED_UP, DeliveryStatus.ON_THE_WAY);

    private final DeliveryRepository deliveries;
    private final DriverRepository drivers;
    private final DeliveryStatusHistoryRepository history;
    private final RemoteDirectory remote; // appels synchrones vers User et Restaurant
    private final DeliveryEventPublisher eventPublisher;

    public DeliveryService(DeliveryRepository deliveries, DriverRepository drivers,
                           DeliveryStatusHistoryRepository history, RemoteDirectory remote,
                           DeliveryEventPublisher eventPublisher) {
        this.deliveries = deliveries;
        this.drivers = drivers;
        this.history = history;
        this.remote = remote;
        this.eventPublisher = eventPublisher;
    }

    // ---- livraisons ----

    /** Les adresses et les coordonnées du client sont relevées une seule fois, ici : un changement ultérieur du profil ne les modifie pas. */
    public DeliveryResponse create(DeliveryRequest r) {
        if (deliveries.existsByOrderId(r.orderId())) {
            throw new ConflictException("Une livraison existe déjà pour la commande " + r.orderId());
        }
        Delivery d = new Delivery();
        d.setOrderId(r.orderId());
        d.setUserId(r.userId());
        d.setRestaurantId(r.restaurantId());
        RemoteDirectory.Customer customer = remote.customer(r.userId());
        d.setDeliveryAddress(customer.address());
        d.setCustomerName(customer.name());
        d.setCustomerPhone(customer.phone());
        d.setPickupAddress(remote.pickupAddress(r.restaurantId()));
        d.setEstimatedMinutes(r.estimatedMinutes());
        deliveries.save(d);
        addHistory(d, "Livraison créée");
        return DeliveryResponse.from(d);
    }

    @Transactional(readOnly = true)
    public DeliveryResponse get(Long id) {
        return DeliveryResponse.from(findDelivery(id));
    }

    @Transactional(readOnly = true)
    public List<DeliveryResponse> list(DeliveryStatus status, Long orderId) {
        List<Delivery> found;
        if (orderId != null) {
            found = deliveries.findByOrderId(orderId);
        } else {
            found = status == null ? deliveries.findAll() : deliveries.findByStatus(status);
        }
        return found.stream().filter(d -> status == null || d.getStatus() == status)
                .map(DeliveryResponse::from).toList();
    }

    public DeliveryResponse assign(Long deliveryId, Long driverId) {
        Delivery d = findDelivery(deliveryId);
        Driver driver = findDriver(driverId);
        if (d.getStatus() != DeliveryStatus.PENDING) {
            throw new ConflictException("La livraison n'est plus en attente : " + d.getStatus());
        }
        if (!driver.isAvailable()) {
            throw new ConflictException("Le livreur n'est pas disponible");
        }
        d.setDriver(driver);
        d.setStatus(DeliveryStatus.ASSIGNED);
        d.setAssignedAt(LocalDateTime.now());
        driver.setAvailable(false);
        addHistory(d, "Affectée au livreur " + driverId);
        eventPublisher.publishStatusChanged(d);
        return DeliveryResponse.from(d);
    }

    public DeliveryResponse updateStatus(Long id, DeliveryStatus next) {
        Delivery d = findDelivery(id);
        if (!TRANSITIONS.get(d.getStatus()).contains(next)) {
            throw new ConflictException("Transition interdite : " + d.getStatus() + " -> " + next);
        }
        d.setStatus(next);
        addHistory(d, null);
        if (next == DeliveryStatus.DELIVERED) {
            d.setDeliveredAt(LocalDateTime.now());
        }
        if ((next == DeliveryStatus.DELIVERED || next == DeliveryStatus.CANCELLED) && d.getDriver() != null) {
            d.getDriver().setAvailable(true);
        }
        eventPublisher.publishStatusChanged(d);
        return DeliveryResponse.from(d);
    }

    @Transactional(readOnly = true)
    public List<StatusHistoryResponse> history(Long id) {
        findDelivery(id);
        return history.findByDeliveryIdOrderById(id).stream().map(StatusHistoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TrackingResponse tracking(Long id) {
        Delivery d = findDelivery(id);
        Driver driver = d.getDriver();
        return new TrackingResponse(d.getId(), d.getStatus(),
                driver == null ? null : driver.getId(),
                driver == null ? null : driver.getLatitude(),
                driver == null ? null : driver.getLongitude(),
                driver == null ? null : driver.getLocationUpdatedAt());
    }

    // ---- livreurs ----

    public DriverResponse createDriver(DriverRequest r) {
        if (drivers.existsByUserId(r.userId())) {
            throw new ConflictException("Un livreur existe déjà pour l'utilisateur " + r.userId());
        }
        remote.requireDriver(r.userId());
        Driver d = new Driver();
        d.setUserId(r.userId());
        d.setVehicleType(r.vehicleType());
        return DriverResponse.from(drivers.save(d));
    }

    @Transactional(readOnly = true)
    public List<DriverResponse> listDrivers(Boolean available) {
        List<Driver> found = available == null ? drivers.findAll() : drivers.findByAvailable(available);
        return found.stream().map(DriverResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DriverResponse getDriver(Long id) {
        return DriverResponse.from(findDriver(id));
    }

    public DriverResponse updateAvailability(Long id, boolean available) {
        Driver d = findDriver(id);
        if (deliveries.existsByDriverIdAndStatusIn(id, ACTIVE)) {
            throw new ConflictException("Le livreur a une livraison en cours");
        }
        d.setAvailable(available);
        return DriverResponse.from(d);
    }

    public DriverResponse updateLocation(Long driverId, LocationRequest r) {
        Driver d = findDriver(driverId);
        d.setLatitude(r.latitude());
        d.setLongitude(r.longitude());
        d.setLocationUpdatedAt(LocalDateTime.now());
        return DriverResponse.from(d);
    }

    private void addHistory(Delivery d, String note) {
        history.save(new DeliveryStatusHistory(d, note));
    }

    private Delivery findDelivery(Long id) {
        return deliveries.findById(id).orElseThrow(() -> new NotFoundException("Livraison introuvable : " + id));
    }

    private Driver findDriver(Long id) {
        return drivers.findById(id).orElseThrow(() -> new NotFoundException("Livreur introuvable : " + id));
    }
}
