package tn.esprit.restaurant_service.exception;

// -> 404
public class ResourceNotFoundException extends RuntimeException {

	public ResourceNotFoundException(String resource, Long id) {
		super(resource + " " + id + " not found");
	}
}
