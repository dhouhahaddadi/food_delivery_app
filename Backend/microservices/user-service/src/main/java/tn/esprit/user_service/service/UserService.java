package tn.esprit.user_service.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.user_service.dto.*;
import tn.esprit.user_service.entity.Address;
import tn.esprit.user_service.entity.Preference;
import tn.esprit.user_service.entity.Role;
import tn.esprit.user_service.entity.UserProfile;
import tn.esprit.user_service.exception.ConflictException;
import tn.esprit.user_service.exception.NotFoundException;
import tn.esprit.user_service.repository.UserProfileRepository;

import java.util.List;

@Service
@Transactional
public class UserService {

    private final UserProfileRepository users;

    public UserService(UserProfileRepository users) {
        this.users = users;
    }

    // ---- profils ----

    public UserResponse create(UserRequest r) {
        if (users.existsByEmail(r.email())) {
            throw new ConflictException("Email déjà utilisé : " + r.email());
        }
        if (users.existsByAccountId(r.accountId())) {
            throw new ConflictException("Un profil existe déjà pour ce compte");
        }
        UserProfile u = new UserProfile();
        u.setAccountId(r.accountId());
        u.setFirstName(r.firstName());
        u.setLastName(r.lastName());
        u.setEmail(r.email());
        u.setPhone(r.phone());
        u.setRole(r.role());
        return UserResponse.from(users.save(u));
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(Role role) {
        List<UserProfile> found = role == null ? users.findAll() : users.findByRole(role);
        return found.stream().map(UserResponse::from).toList();
    }

    public UserResponse update(Long id, UserUpdateRequest r) {
        UserProfile u = find(id);
        if (!u.getEmail().equals(r.email()) && users.existsByEmail(r.email())) {
            throw new ConflictException("Email déjà utilisé : " + r.email());
        }
        u.setFirstName(r.firstName());
        u.setLastName(r.lastName());
        u.setEmail(r.email());
        u.setPhone(r.phone());
        return UserResponse.from(u);
    }

    /** Un compte n'est jamais supprimé : il passe à DISABLED. */
    public void disable(Long id) {
        find(id).disable();
    }

    // ---- adresses ----

    public AddressResponse addAddress(Long userId, AddressRequest r) {
        UserProfile u = find(userId);
        Address a = new Address();
        a.setUser(u);
        boolean first = u.getAddresses().isEmpty();
        copy(r, a);
        u.getAddresses().add(a);
        if (first || Boolean.TRUE.equals(r.isDefault())) {
            makeDefault(u, a);
        }
        users.flush(); // attribue l'id de l'adresse avant la réponse
        return AddressResponse.from(a);
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> listAddresses(Long userId) {
        return find(userId).getAddresses().stream().map(AddressResponse::from).toList();
    }

    public AddressResponse updateAddress(Long userId, Long addressId, AddressRequest r) {
        UserProfile u = find(userId);
        Address a = findAddress(u, addressId);
        copy(r, a);
        if (Boolean.TRUE.equals(r.isDefault())) {
            makeDefault(u, a);
        }
        return AddressResponse.from(a);
    }

    public void deleteAddress(Long userId, Long addressId) {
        UserProfile u = find(userId);
        Address a = findAddress(u, addressId);
        u.getAddresses().remove(a);
        // L'utilisateur garde une adresse par défaut tant qu'il lui en reste une
        if (a.isDefault() && !u.getAddresses().isEmpty()) {
            u.getAddresses().get(0).markAsDefault();
        }
    }

    // ---- préférences ----

    /** Renvoie les valeurs par défaut si l'utilisateur n'a encore rien choisi. */
    @Transactional(readOnly = true)
    public PreferenceDto getPreferences(Long userId) {
        Preference p = find(userId).getPreference();
        return PreferenceDto.from(p == null ? new Preference() : p);
    }

    public PreferenceDto savePreferences(Long userId, PreferenceDto r) {
        UserProfile u = find(userId);
        Preference p = u.getPreference();
        if (p == null) {
            p = new Preference();
            p.setUser(u);
            u.setPreference(p);
        }
        p.setDietType(r.dietType());
        p.setAllergies(r.allergies());
        p.setFavoriteCuisines(r.favoriteCuisines());
        p.setNotificationsEnabled(r.notificationsEnabled());
        return PreferenceDto.from(p);
    }

    // ---- outils ----

    private void copy(AddressRequest r, Address a) {
        a.setLabel(r.label());
        a.setStreet(r.street());
        a.setCity(r.city());
        a.setPostalCode(r.postalCode());
        a.setLatitude(r.latitude());
        a.setLongitude(r.longitude());
    }

    /** Une seule adresse par défaut par utilisateur. */
    private void makeDefault(UserProfile u, Address chosen) {
        u.getAddresses().forEach(a -> a.setDefault(false));
        chosen.markAsDefault();
    }

    private UserProfile find(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Utilisateur introuvable : " + id));
    }

    private Address findAddress(UserProfile u, Long addressId) {
        return u.getAddresses().stream().filter(a -> a.getId().equals(addressId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Adresse introuvable : " + addressId));
    }
}
