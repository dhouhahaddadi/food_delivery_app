package tn.esprit.restaurant_service.exception;

// -> 400 : requête bien formée mais qui viole une règle métier
// (ex. catégorie d'un autre restaurant, horaires incohérents)
public class BusinessValidationException extends RuntimeException {

	public BusinessValidationException(String message) {
		super(message);
	}
}
