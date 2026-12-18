package org.opentripplanner.middleware.models.legacyplan;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.opentripplanner.middleware.models.MonitoredTrip;
import org.opentripplanner.middleware.otp.OtpGraphQLTransportMode;
import org.opentripplanner.middleware.otp.OtpGraphQLVariables;
import org.opentripplanner.middleware.otp.graphql.PlanCoordinateInput;
import org.opentripplanner.middleware.otp.graphql.PlanLabeledLocationInput;
import org.opentripplanner.middleware.otp.graphql.PlanLocationInput;
import org.opentripplanner.middleware.otp.graphql.PlanModesInput;
import org.opentripplanner.middleware.otp.graphql.PlanTransitModesInput;
import org.opentripplanner.middleware.otp.graphql.TransportMode;
import org.opentripplanner.middleware.persistence.Persistence;
import org.opentripplanner.middleware.utils.DateTimeUtils;

import java.util.List;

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

        if (legacyVariables.modes != null) {
            // Transit modes in legacy plan query have no qualifiers.
            List<String> legacyModes = legacyVariables.modes.stream().map(Object::toString).toList();
            // Subset of OTP transit modes (excludes airplane, carpool, coach, snow, taxi)
            List<String> transitModes = List.of(
                "BUS", "CABLE_CAR", "FERRY", "FUNICULAR", "GONDOLA", "MONORAIL", "RAIL", "SUBWAY", "TRAM", "TROLLEYBUS"
            );

            converted.modesList = legacyVariables.modes.stream().map(
                mode -> {
                    OtpGraphQLTransportModeLegacyPlan editedMode = new OtpGraphQLTransportModeLegacyPlan(mode.mode, mode.qualifier);
                    // Common known exceptions for CAR_PARK and BICYCLE_RENT and SCOOTER_RENT
                    if ("PARK".equals(mode.qualifier)) {
                        editedMode.qualifier = "PARKING";
                    }
                    if ("RENT".equals(mode.qualifier)) {
                        editedMode.qualifier = "RENTAL";
                    }

                    return OtpGraphQLTransportMode.fromNewModeString(editedMode.toString());
                }
            ).toList();


            PlanModesInput modes = new PlanModesInput();
            converted.modes = modes;
            if (legacyModes.stream().anyMatch(transitModes::contains)) {
                modes.transitOnly = true;

                PlanTransitModesInput transit = new PlanTransitModesInput();
                modes.transit = transit;

                transit.transit = legacyModes.stream()
                    .filter(transitModes::contains)
                    .map(TransportMode::new)
                    .toList();

                // Access, transfer and egress can be complicated depending on the primary mode.

                transit.access = List.of("WALK");
                transit.transfer = List.of("WALK");
                transit.egress = List.of("WALK");
                // CAR_PARKING and BICYCLE_PARKING: access is car/bike, transfer and egress is walk.
                if (legacyModes.contains("CAR_PARK")) {
                    transit.access = List.of("CAR_PARKING");
                } else if (legacyModes.contains("BICYCLE_PARK")) {
                    transit.access = List.of("BICYCLE_PARKING");
                }
            } else {
                modes.directOnly = true;
                modes.direct = converted.modesList.stream().map(mode -> mode.mode).toList();
            }
        }

        converted.arriveBy = legacyVariables.arriveBy;
        converted.banned = legacyVariables.banned;
        converted.bikeReluctance = legacyVariables.bikeReluctance;
        converted.carReluctance = legacyVariables.carReluctance;
        converted.mobilityProfile = legacyVariables.mobilityProfile;
        converted.numItineraries = legacyVariables.numItineraries;
        converted.preferred = legacyVariables.preferred;
        converted.unpreferred = legacyVariables.unpreferred;
        converted.walkReluctance = legacyVariables.walkReluctance;
        converted.walkSpeed = legacyVariables.walkSpeed;
        converted.wheelchair = legacyVariables.wheelchair;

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

    public static MonitoredTrip convert(MonitoredTripLegacyPlan trip) {
        MonitoredTrip convertedTrip = new MonitoredTrip();
        convertedTrip.id = trip.id;

        convertedTrip.arrivalVarianceMinutesThreshold = trip.arrivalVarianceMinutesThreshold;
        convertedTrip.departureVarianceMinutesThreshold = trip.departureVarianceMinutesThreshold;
        convertedTrip.leadTimeInMinutes = trip.leadTimeInMinutes;
        convertedTrip.excludeFederalHolidays = trip.excludeFederalHolidays;
        convertedTrip.friday = trip.friday;
        convertedTrip.from = trip.from;
        convertedTrip.isActive = trip.isActive;
        convertedTrip.isDeleted = trip.isDeleted;
        convertedTrip.itinerary = trip.itinerary;
        convertedTrip.itineraryExistence = trip.itineraryExistence;
        convertedTrip.journeyState = trip.journeyState;
        convertedTrip.monday = trip.monday;
        convertedTrip.notifyAtLeadingInterval = trip.notifyAtLeadingInterval;
        convertedTrip.notifyOnAlert = trip.notifyOnAlert;
        convertedTrip.notifyOnItineraryChange = trip.notifyOnItineraryChange;
        convertedTrip.snoozed = trip.snoozed;
        convertedTrip.saturday = trip.saturday;
        convertedTrip.thursday = trip.thursday;
        convertedTrip.to = trip.to;
        convertedTrip.tripName = trip.tripName;
        convertedTrip.tuesday = trip.tuesday;
        convertedTrip.userId = trip.userId;

        convertedTrip.otp2QueryParams = new OtpGraphQLVariables();
        convertedTrip.otp2QueryParams = trip.otp2QueryParams != null
            ? convert(trip.otp2QueryParams)
            : new OtpGraphQLVariables();

        return convertedTrip;
    }

    public static void migrateAllTrips() {
        for (MonitoredTripLegacyPlan trip : Persistence.monitoredTripsLegacyPlan.getAll()) {
            MonitoredTrip convertedTrip = convert(trip);
            Persistence.monitoredTrips.replace(convertedTrip.id, convertedTrip);
        }
    }
}
