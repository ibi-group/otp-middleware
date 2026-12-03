package org.opentripplanner.middleware.connecteddataplatform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.opentripplanner.middleware.otp.graphql.PlanModesInput;
import org.opentripplanner.middleware.otp.graphql.PlanTransitModesInput;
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

        PlanModesInput transitInput = new PlanModesInput();
        // Imply (i.e. do not specify) walk on access, egress, transfer
        transitInput.transit = new PlanTransitModesInput();
        transitInput.transit.transit = List.of(
            transportMode("SUBWAY"),
            transportMode("BUS")
        );
        transitInput.transitOnly = true;

        PlanModesInput incompleteAccessModeInput = new PlanModesInput();
        incompleteAccessModeInput.transit = new PlanTransitModesInput();
        incompleteAccessModeInput.transit.egress = List.of("BICYCLE");

        return Stream.of(
            Arguments.of(null, Set.of("")),
            Arguments.of(new PlanModesInput(), Set.of("")),
            Arguments.of(walkOnlyInput, Set.of("", "WALK")),
            Arguments.of(walkAccessModeInput, Set.of("", "WALK")),
            Arguments.of(transitInput, Set.of("", "SUBWAY", "BUS")),
            Arguments.of(incompleteAccessModeInput, Set.of("", "BICYCLE"))
        );
    }

    private static TransportMode transportMode(String mode) {
        TransportMode transportMode = new TransportMode();
        transportMode.mode = mode;
        return transportMode;
    }
}
