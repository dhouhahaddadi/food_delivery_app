package tn.esprit.orderpayment.client.dto;

public record UserDto(Long id, String firstName, String lastName, String email, String phone, String status) {

    public boolean active() {
        return "ACTIVE".equals(status);
    }
}
