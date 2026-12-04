package org.opentripplanner.middleware.connecteddataplatform;

import org.opentripplanner.middleware.models.TripRequest;
import org.opentripplanner.middleware.models.TripSummary;
import org.opentripplanner.middleware.otp.graphql.PlanDateTimeInput;
import org.opentripplanner.middleware.otp.graphql.PlanLocationInput;
import org.opentripplanner.middleware.otp.graphql.PlanModesInput;
import org.opentripplanner.middleware.otp.graphql.PlanTransitModesInput;
import org.opentripplanner.middleware.otp.graphql.QueryVariables;
import org.opentripplanner.middleware.otp.graphql.TransportMode;
import org.opentripplanner.middleware.otp.response.Itinerary;
import org.opentripplanner.middleware.otp.response.Leg;
import org.opentripplanner.middleware.otp.response.RoutingError;
import org.opentripplanner.middleware.utils.Coordinates;
import org.opentripplanner.middleware.utils.DateTimeUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.opentripplanner.middleware.utils.DateTimeUtils.OTP_DATETIME_FORMAT_PATTERN;
import static org.opentripplanner.middleware.utils.DateTimeUtils.getStringFromDate;

/**
 * Anonymous version of {@link TripRequest} containing only parameters
 * that don't contain precise user or location data.
 */
public class AnonymizedTripRequest {

    /**
     * Request Id. Id for trip requests planned together but representing different modes.
     */
    public String requestId;

    /**
     * From place. Trip starting point.
     */
    public Coordinates fromPlace;

    /**
     * To place. Trip end point.
     */
    public Coordinates toPlace;

    /** The date the trip request was made. */
    public String date;

    /** The time the trip request was made. */
    public String time;

    /** Either 'arrive by' or 'depart at'. */
    public AnonymousTripType timeSelection;

    /** Transit modes selected by user. */
    public List<String> mode;

    /** Maximum walking distance defined by user. */
    public String maxWalkDistance;

    /** Trip optimization specified by user. */
    public String optimize;

    /**
     * A list of possible itineraries for all trip summaries.
     */
    public List<AnonymizedItinerary> itineraries = new ArrayList<>();

    /**
     * A list of routing errors, and fields which caused them.
     */
    public List<RoutingError> errors;

    /**
     * This no-arg constructor exists for JSON deserialization.
     */
    public AnonymizedTripRequest() {
    }

    public AnonymizedTripRequest(TripRequest tripRequest, Iterable<TripSummary> tripSummaries) {
        this.requestId = tripRequest.batchId;
        this.fromPlace = getPlaceCoordinates(tripSummaries, true, tripRequest.origin.location);
        this.toPlace = getPlaceCoordinates(tripSummaries, false, tripRequest.destination.location);

        QueryVariables queryVariables = tripRequest.otp2QueryParams;
        if (queryVariables != null) {
            PlanDateTimeInput dateTime = queryVariables.dateTime;
            // Handle null if for any reason the dateTime field persisted in the TripRequest is null or missing.
            if (dateTime != null) {
                this.timeSelection = dateTime.latestArrival != null
                    ? AnonymousTripType.ARRIVE_BY
                    : AnonymousTripType.DEPART_AT;

                // Default to current time
                LocalDateTime parsedDate = DateTimeUtils.nowAsLocalDateTime();
                if (this.timeSelection == AnonymousTripType.DEPART_AT) {
                    parsedDate = DateTimeUtils.getDateTimeFromString(dateTime.earliestDeparture, OTP_DATETIME_FORMAT_PATTERN);
                }
                if (this.timeSelection == AnonymousTripType.ARRIVE_BY) {
                    parsedDate = DateTimeUtils.getDateTimeFromString(dateTime.latestArrival, OTP_DATETIME_FORMAT_PATTERN);
                }

                this.date = getStringFromDate(parsedDate, "yyyy-MM-dd");
                this.time = getStringFromDate(parsedDate, "HH:mm");
            }
            this.mode = getModesForAnonymizedRequests(queryVariables.modesList);
        }

        // Extract all trip summary itineraries, convert to anonymized itineraries and group.
        int tripSummaryId = 1;
        for (TripSummary tripSummary : tripSummaries) {
            if (tripSummary.errors != null && !tripSummary.errors.isEmpty()) {
                // If trip summary has an error, add it to the anonymized trip request and don't attempt to process the
                // trip summary itineraries, because there won't be any.
                this.errors = tripSummary.errors;
                break;
            }
            itineraries.addAll(getItineraries(tripSummaryId++, tripSummary));
        }
    }

    /**
     * Workout if the first or last leg is a transit leg. If the leg is a transit leg the coordinates provided by OTP
     * can be used. If not they are removed. The place value is assumed to be in the format 'location::lat,lon'.
     */
    private static Coordinates getPlaceCoordinates(
        Iterable<TripSummary> tripSummaries,
        boolean isFirstLeg,
        PlanLocationInput place
    ) {
        for (TripSummary tripSummary : tripSummaries) {
            if (!areAllFirstOrLastLegsTransit(tripSummary.itineraries, isFirstLeg)) {
                // If any trip summary itinerary first or last leg is not public, do not provide coordinates.
                return null;
            }
        }

        return new Coordinates(place.coordinate.latitude, place.coordinate.longitude);
    }

    /**
     * If all first/last legs in all itineraries are transit, return true. If any first/last leg is non transit,
     * return false.
     */
    static boolean areAllFirstOrLastLegsTransit(List<Itinerary> itineraries, boolean isFirstLeg) {
        if (itineraries == null) {
            // If no itineraries are provided assume non transit leg.
            return false;
        }

        boolean isTransitLeg = false;
        for (Itinerary itinerary : itineraries) {
            List<Leg> legs = itinerary.legs;
            if (legs != null && !legs.isEmpty()) {
                isTransitLeg = (isFirstLeg)
                    ? legs.get(0).transitLeg
                    : legs.get(legs.size() - 1).transitLeg;
                if (!isTransitLeg) {
                    // If the leg is non transit there is no need to check the remaining itineraries.
                    break;
                }
            }
        }
        return isTransitLeg;
    }

    /**
     * Extract modes explicitly defined from the trip request and return as a list.
     * @return A list of strings, and at a minimum, a list with one element which is an empty string.
     */
    public static List<String> getModes(PlanModesInput tripRequestModes) {
        List<String> modes = new ArrayList<>();

        if (tripRequestModes != null) {
            if (tripRequestModes.direct != null) {
                modes.addAll(tripRequestModes.direct);
            }

            PlanTransitModesInput transitInput = tripRequestModes.transit;
            if (transitInput != null) {
                if (transitInput.access != null) {
                    modes.addAll(transitInput.access);
                }
                if (transitInput.egress != null) {
                    modes.addAll(transitInput.egress);
                }
                if (transitInput.transfer != null) {
                    modes.addAll(transitInput.transfer);
                }
                if (transitInput.transit != null) {
                    modes.addAll(transitInput.transit.stream().map(TransportMode::toString).toList());
                }
            }
        }

        if (modes.isEmpty()) modes.add("");
        return modes;
    }

    /**
     * Extract modes from the trip request and return as an array.
     * @return A list of strings, and at a minimum, a list with one element which is an empty string.
     */
    public static List<String> getModesForAnonymizedRequests(List<TransportMode> modesList) {
        List<String> modes = new ArrayList<>();
        if (modesList != null) {
            modes.addAll(modesList.stream().map(TransportMode::toString).toList());
        }

        if (modes.isEmpty()) {
            modes.add("");
        }
        return modes;
    }

    /**
     * Extract trip summary itineraries.
     */
    private List<AnonymizedItinerary> getItineraries(
        int tripSummaryId,
        TripSummary tripSummary
    ) {
        List<AnonymizedItinerary> anonymizedItineraries = new ArrayList<>();
        if (tripSummary.itineraries == null) {
            return anonymizedItineraries;
        }
        int itineraryIndex = 1;
        for (Itinerary itinerary : tripSummary.itineraries) {
            AnonymizedItinerary itin = new AnonymizedItinerary();
            itin.tripSummaryId = tripSummaryId;
            itin.itineraryIndex = itineraryIndex++;
            itin.duration = itinerary.duration;
            itin.startTime = itinerary.startTime;
            itin.endTime = itinerary.endTime;
            itin.transfers = itinerary.transfers;
            itin.waitingTime = itinerary.waitingTime;
            itin.walkDistance = itinerary.walkDistance;
            itin.walkTime = itinerary.walkTime;
            if (itinerary.legs != null) {
                processLegCoordinates(itinerary.legs);
                itinerary.legs.forEach(leg -> itin.legs.add(new AnonymizedLeg(leg)));
            }
            anonymizedItineraries.add(itin);
        }
        return anonymizedItineraries;
    }

    /**
     * Define the coordinates for all legs. If the leg is non-transit and is before the first transit leg or after
     * the last transit leg the coordinates must be removed for privacy. Any transit legs or non-transit legs
     * between the first and last transit legs, the coordinates can be provided.
     */
    private void processLegCoordinates(List<Leg> legs) {
        int firstTransitLegIndex = getFirstTransitLeg(legs);
        // No need to find the last transit leg if the first transit leg indicates that all legs are non-transit.
        int lastTransitLegIndex = (firstTransitLegIndex == Integer.MAX_VALUE) ? Integer.MIN_VALUE : getLastTransitLeg(legs);
        for (int i = 0; i <= legs.size() - 1; i++) {
            Leg leg = legs.get(i);
            if (Boolean.TRUE.equals(!leg.transitLeg) && (i < firstTransitLegIndex || i > lastTransitLegIndex)) {
                // The non-transit leg is before the first transit leg or after the last transit leg, remove the
                // coordinates.
                removeCoordinatesFromLeg(leg);
            }
        }
    }

    /**
     * Define the position of the first transit leg. If all legs are non-transit return {@link Integer#MAX_VALUE} to
     * represent this. This will then force the calling method to remove coordinates from all legs.
     */
    private int getFirstTransitLeg(List<Leg> legs) {
        for (int i = 0; i <= legs.size() - 1; i++) {
            if (Boolean.TRUE.equals(legs.get(i).transitLeg)) {
                return i;
            }
        }
        return Integer.MAX_VALUE;
    }

    /**
     * Define the position of the last transit leg. If all legs are non-transit return {@link Integer#MIN_VALUE} to
     * represent this. This will then force the calling method to remove coordinates from all legs.
     */
    private int getLastTransitLeg(List<Leg> legs) {
        for (int i = legs.size() - 1; i >= 0; i--) {
            if (Boolean.TRUE.equals(legs.get(i).transitLeg)) {
                return i;
            }
        }
        return Integer.MIN_VALUE;
    }

    /**
     * Remove the coordinate values from a leg.
     */
    private void removeCoordinatesFromLeg(Leg leg) {
        leg.from.lat = null;
        leg.from.lon = null;
        leg.to.lat = null;
        leg.to.lon = null;
    }
}
