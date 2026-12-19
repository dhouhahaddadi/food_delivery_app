package tn.esprit.restaurant_service.exception;

// -> 409
public class ConflictException extends RuntimeException {

	public ConflictException(String message) {
		super(message);
	}
}
