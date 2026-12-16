package org.opentripplanner.middleware.models.legacyplan;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.opentripplanner.middleware.otp.OtpGraphQLVariables;
import org.opentripplanner.middleware.otp.graphql.PlanCoordinateInput;
import org.opentripplanner.middleware.otp.graphql.PlanLabeledLocationInput;
import org.opentripplanner.middleware.otp.graphql.PlanLocationInput;
import org.opentripplanner.middleware.utils.DateTimeUtils;

public class MonitoredTripLegacyPlanConverter {
    public static OtpGraphQLVariables convert(OtpGraphQLVariablesLegacyPlan legacyVariables) {
        OtpGraphQLVariables converted = new OtpGraphQLVariables();
        if (legacyVariables.date != null && legacyVariables.time != null) {
            converted.dateTime = DateTimeUtils.getDateTime(legacyVariables.date, legacyVariables.time, legacyVariables.arriveBy);
        }

        if (legacyVariables.fromPlace != null) {
            converted.origin = createPlace(legacyVariables.fromPlace);
        }
        if (legacyVariables.toPlace != null) {
            converted.destination = createPlace(legacyVariables.toPlace);
        }

        // Still populate arriveBy, date, and time in the planConnection params,
        // but these are only for reference.
        converted.arriveBy = legacyVariables.arriveBy;
        converted.date = legacyVariables.date;
        converted.time = legacyVariables.time;

        return converted;
    }

    private static @NonNull PlanLabeledLocationInput createPlace(String legacyPlaceString) {
        String[] placeParts = legacyPlaceString.split("::");
        PlanLabeledLocationInput place = new PlanLabeledLocationInput();
        if (placeParts.length > 1) {
            place.label = placeParts[0];
        }
        String[] coordParts = placeParts[placeParts.length - 1].split(",");
        if (coordParts.length == 2) {
            place.location = new PlanLocationInput();
            place.location.coordinate = new PlanCoordinateInput();
            // TODO parse error handling
            place.location.coordinate.latitude = Double.parseDouble(coordParts[0]);
            place.location.coordinate.longitude = Double.parseDouble(coordParts[1]);
        }
        return place;
    }
}
