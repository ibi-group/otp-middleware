package org.opentripplanner.middleware.connecteddataplatform;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.opentripplanner.middleware.models.TripRequest;
import org.opentripplanner.middleware.otp.graphql.PlanCoordinateInput;
import org.opentripplanner.middleware.otp.graphql.PlanDateTimeInput;
import org.opentripplanner.middleware.otp.graphql.PlanLabeledLocationInput;
import org.opentripplanner.middleware.otp.graphql.PlanLocationInput;
import org.opentripplanner.middleware.otp.graphql.PlanModesInput;
import org.opentripplanner.middleware.otp.graphql.PlanTransitModesInput;
import org.opentripplanner.middleware.otp.graphql.QueryVariables;
import org.opentripplanner.middleware.otp.graphql.TransportMode;
import org.opentripplanner.middleware.otp.response.Itinerary;
import org.opentripplanner.middleware.otp.response.Leg;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AnonymizedTripRequestTest {
    @Test
    void canCheckAllLastLegsTransit() {
        Leg transitLeg = new Leg();
        transitLeg.transitLeg = true;
        Leg walkLeg = new Leg();
        walkLeg.transitLeg = false;

        Itinerary itin1 = new Itinerary();
        itin1.legs = List.of(walkLeg);
        Itinerary itin2 = new Itinerary();
        itin2.legs = List.of(transitLeg, walkLeg);

        assertFalse(AnonymizedTripRequest.areAllFirstOrLastLegsTransit(List.of(itin1, itin2), false));
    }

    @ParameterizedTest
    @MethodSource("getRetrieveModeCases")
    void canRetrieveModes(PlanModesInput input, Set<String> expected) {
        List<String> result = AnonymizedTripRequest.getModes(input);
        assertEquals(expected, Set.copyOf(result));
    }

    private static Stream<Arguments> getRetrieveModeCases() {
        PlanModesInput walkOnlyInput = new PlanModesInput();
        List<String> walkOnly = List.of("WALK");
        walkOnlyInput.direct = walkOnly;
        walkOnlyInput.directOnly = true;

        PlanModesInput walkAccessModeInput = new PlanModesInput();
        walkAccessModeInput.transit = new PlanTransitModesInput();
        walkAccessModeInput.transit.transit = List.of();
        walkAccessModeInput.transit.access = walkOnly;
        walkAccessModeInput.transit.egress = walkOnly;
        walkAccessModeInput.transit.transfer = walkOnly;

        PlanModesInput incompleteAccessModeInput = new PlanModesInput();
        incompleteAccessModeInput.transit = new PlanTransitModesInput();
        incompleteAccessModeInput.transit.egress = List.of("BICYCLE");

        return Stream.of(
            Arguments.of(null, Set.of("")),
            Arguments.of(new PlanModesInput(), Set.of("")),
            Arguments.of(walkOnlyInput, Set.of("", "WALK")),
            Arguments.of(walkAccessModeInput, Set.of("", "WALK")),
            Arguments.of(createSimpleTransitInput(), Set.of("", "SUBWAY", "BUS")),
            Arguments.of(incompleteAccessModeInput, Set.of("", "BICYCLE"))
        );
    }

    private static @NonNull PlanModesInput createSimpleTransitInput() {
        PlanModesInput transitInput = new PlanModesInput();
        // Imply (i.e. do not specify) walk on access, egress, transfer
        transitInput.transit = new PlanTransitModesInput();
        transitInput.transit.transit = List.of(
            transportMode("SUBWAY"),
            transportMode("BUS")
        );
        transitInput.transitOnly = true;
        return transitInput;
    }

    private static @NonNull TransportMode transportMode(String mode) {
        TransportMode transportMode = new TransportMode();
        transportMode.mode = mode;
        return transportMode;
    }

    @ParameterizedTest
    @MethodSource("buildAnonymizedTripRequestCases")
    void buildAnonymizedTripRequest(String date, String time, AnonymousTripType timeSelection) {
        QueryVariables variables = new QueryVariables();
        variables.destination = new PlanLabeledLocationInput();
        variables.destination.label = "destination";
        variables.destination.location = new PlanLocationInput();
        variables.destination.location.coordinate = new PlanCoordinateInput();
        variables.origin = new PlanLabeledLocationInput();
        variables.origin.label = "origin";
        variables.origin.location = new PlanLocationInput();
        variables.origin.location.coordinate = new PlanCoordinateInput();
        variables.modes = createSimpleTransitInput();
        if (date != null && time != null) {
            variables.dateTime = new PlanDateTimeInput();
            String dateTimeString = String.format("%sT%s-05:00", date, time);
            if (timeSelection == AnonymousTripType.DEPART_AT) {
                variables.dateTime.earliestDeparture = dateTimeString;
            } else {
                variables.dateTime.latestArrival = dateTimeString;
            }
        }

        TripRequest tripRequest = new TripRequest();
        tripRequest.otp2QueryParams = variables;
        tripRequest.origin = variables.origin;
        tripRequest.destination = variables.destination;

        AnonymizedTripRequest anonymized = new AnonymizedTripRequest(tripRequest, List.of());
        assertEquals(date, anonymized.date);
        assertEquals(time, anonymized.time);
        assertEquals(timeSelection, anonymized.timeSelection);
    }

    private static Stream<Arguments> buildAnonymizedTripRequestCases() {
        return Stream.of(
            Arguments.of(null, null, null),
            Arguments.of("2026-04-18", "14:37", AnonymousTripType.DEPART_AT),
            Arguments.of("2026-04-18", "14:37", AnonymousTripType.ARRIVE_BY)
        );
    }
}
