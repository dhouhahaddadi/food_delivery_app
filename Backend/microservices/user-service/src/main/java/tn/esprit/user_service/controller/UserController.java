package tn.esprit.user_service.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.user_service.dto.*;
import tn.esprit.user_service.entity.Role;
import tn.esprit.user_service.service.UserService;

import java.util.List;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    // ---- profils ----

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody UserRequest request) {
        return service.create(request);
    }

    /** Appelé en synchrone par Order & Payment et Delivery (OpenFeign). */
    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping
    public List<UserResponse> list(@RequestParam(required = false) Role role) {
        return service.list(role);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        return service.update(id, request);
    }

    /** Désactive le compte : il n'est jamais supprimé. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(@PathVariable Long id) {
        service.disable(id);
    }

    // ---- adresses ----

    @PostMapping("/{id}/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    public AddressResponse addAddress(@PathVariable Long id, @Valid @RequestBody AddressRequest request) {
        return service.addAddress(id, request);
    }

    @GetMapping("/{id}/addresses")
    public List<AddressResponse> listAddresses(@PathVariable Long id) {
        return service.listAddresses(id);
    }

    @PutMapping("/{id}/addresses/{addressId}")
    public AddressResponse updateAddress(@PathVariable Long id, @PathVariable Long addressId,
                                         @Valid @RequestBody AddressRequest request) {
        return service.updateAddress(id, addressId, request);
    }

    @DeleteMapping("/{id}/addresses/{addressId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAddress(@PathVariable Long id, @PathVariable Long addressId) {
        service.deleteAddress(id, addressId);
    }

    // ---- préférences ----

    @GetMapping("/{id}/preferences")
    public PreferenceDto getPreferences(@PathVariable Long id) {
        return service.getPreferences(id);
    }

    @PutMapping("/{id}/preferences")
    public PreferenceDto savePreferences(@PathVariable Long id, @Valid @RequestBody PreferenceDto request) {
        return service.savePreferences(id, request);
    }
}
