package tn.esprit.restaurant_service.dto;

import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalTime;

// Un jour de la semaine. Si le jour n'est pas fermé, openTime et closeTime sont obligatoires.
// closed est un Boolean (et non un boolean) : il peut être omis dans le JSON, il vaut alors false.
public record OpeningHoursRequest(
		@NotNull(message = "dayOfWeek is required (MONDAY ... SUNDAY)")
		DayOfWeek dayOfWeek,

		LocalTime openTime,

		LocalTime closeTime,

		Boolean closed
) {

	public boolean isClosed() {
		return Boolean.TRUE.equals(closed);
	}
}
