package org.opentripplanner.middleware.models.legacyplan;

import jersey.repackaged.com.google.common.collect.Lists;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.opentripplanner.middleware.utils.DateTimeUtils;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MonitoredTripLegacyPlanConverterTest {
    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void canConvertDateTime(boolean isArriveBy) {
        OtpGraphQLVariablesLegacyPlan legacyVariables = new OtpGraphQLVariablesLegacyPlan();
        legacyVariables.arriveBy = isArriveBy;
        legacyVariables.date = "2026-05-31";
        legacyVariables.time = "14:37";

        var result = MonitoredTripLegacyPlanConverter.convert(legacyVariables);

        assertNotNull(result);
        assertNotNull(result.dateTime);
        String dateTimeValue = isArriveBy
            ? result.dateTime.latestArrival
            : result.dateTime.earliestDeparture;
        assertNotNull(dateTimeValue);
        assertEquals(DateTimeUtils.getStringFromDate(
            DateTimeUtils.makeOtpZonedDateTime(
                legacyVariables.date, legacyVariables.time).toOffsetDateTime(),
                DateTimeUtils.OTP_DATETIME_FORMAT_PATTERN
            ),
            dateTimeValue
        );

        // Should still populate legacy fields date and time in the planConnection parameters,
        // for reference.
        assertEquals(result.arriveBy, legacyVariables.arriveBy);
        assertEquals(result.date, legacyVariables.date);
        assertEquals(result.time, legacyVariables.time);
    }

    @Test
    void canConvertOriginAndDestination() {
        OtpGraphQLVariablesLegacyPlan legacyVariables = new OtpGraphQLVariablesLegacyPlan();
        legacyVariables.fromPlace = "Trip start::33.123,-84.567";
        legacyVariables.toPlace = "Trip end::33.789,-84.123";

        var result = MonitoredTripLegacyPlanConverter.convert(legacyVariables);

        assertNotNull(result);
        assertNotNull(result.origin);
        assertNotNull(result.destination);

        assertEquals("Trip start", result.origin.label);
        assertNotNull(result.origin.location.coordinate);
        assertEquals(33.123, result.origin.location.coordinate.latitude, 0.0005);
        assertEquals(-84.567, result.origin.location.coordinate.longitude, 0.0005);

        assertEquals("Trip end", result.destination.label);
        assertNotNull(result.destination.location.coordinate);
        assertEquals(33.789, result.destination.location.coordinate.latitude, 0.0005);
        assertEquals(-84.123, result.destination.location.coordinate.longitude, 0.0005);
    }

    @Test
    void canConvertModesList() {
        OtpGraphQLVariablesLegacyPlan legacyVariables = new OtpGraphQLVariablesLegacyPlan();
        legacyVariables.modes = List.of(
            new OtpGraphQLTransportModeLegacyPlan("WALK", null),
            new OtpGraphQLTransportModeLegacyPlan("BUS", null),
            new OtpGraphQLTransportModeLegacyPlan("CAR", "PARK"),
            new OtpGraphQLTransportModeLegacyPlan("BICYCLE", "RENT")
        );

        var result = MonitoredTripLegacyPlanConverter.convert(legacyVariables);
        assertNotNull(result);
        assertEquals(
            Set.of("WALK", "BUS", "CAR_PARKING", "BICYCLE_RENTAL"),
            result.modesList.stream().map(mode -> mode.mode).collect(Collectors.toSet())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "BICYCLE", "CAR" })
    void canConvertParkAndRideModes(String vehicleType) {
        OtpGraphQLVariablesLegacyPlan legacyVariables = new OtpGraphQLVariablesLegacyPlan();
        legacyVariables.modes = Lists.newArrayList(
            new OtpGraphQLTransportModeLegacyPlan("WALK", null),
            new OtpGraphQLTransportModeLegacyPlan("BUS", null),
            new OtpGraphQLTransportModeLegacyPlan("SUBWAY", null)
        );
        boolean isWalk = vehicleType.isEmpty();
        String expectedAccessMode = "WALK";
        if (!isWalk) {
            legacyVariables.modes.add(new OtpGraphQLTransportModeLegacyPlan(vehicleType, "PARK"));
            expectedAccessMode = vehicleType + "_PARKING";
        }

        var result = MonitoredTripLegacyPlanConverter.convert(legacyVariables);
        assertNotNull(result);
        assertNotNull(result.modes);
        // directOnly must be set to false and transitOnly must be set to true (no no-transit results)
        // because we are looking for a drive+transit search in this test.
        assertFalse(result.modes.directOnly);
        assertTrue(result.modes.transitOnly);
        assertNull(result.modes.direct);
        assertEquals(List.of(expectedAccessMode), result.modes.transit.access);
        // Walk on transfer and egress, the traveler gave up their car at the first transit stop.
        assertEquals(List.of("WALK"), result.modes.transit.transfer);
        assertEquals(List.of("WALK"), result.modes.transit.egress);
        // Transit modes should include bus and subway for this case.
        assertEquals(
            Set.of("BUS", "SUBWAY"),
            result.modes.transit.transit.stream().map(mode -> mode.mode).collect(Collectors.toSet())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = { "WALK", "BICYCLE", "CAR", "BICYCLE_RENT" })
    void canConvertDirectOnlyModes(String mode) {
        String convertedMode = mode;
        String basicMode = mode;
        String qualifier = null;
        if ("BICYCLE_RENT".equals(mode)) {
            convertedMode = "BICYCLE_RENTAL";
            basicMode = "BICYCLE";
            qualifier = "RENT";
        }

        OtpGraphQLVariablesLegacyPlan legacyVariables = new OtpGraphQLVariablesLegacyPlan();
        legacyVariables.modes = List.of(new OtpGraphQLTransportModeLegacyPlan(basicMode, qualifier));

        var result = MonitoredTripLegacyPlanConverter.convert(legacyVariables);
        assertNotNull(result);
        assertNotNull(result.modes);
        // directOnly must be set to true and transitOnly must be set to false
        // because we are looking for a direct mode (walk only, bike only, etc) search in this test.
        assertTrue(result.modes.directOnly);
        assertFalse(result.modes.transitOnly);
        assertNull(result.modes.transit);
        assertEquals(List.of(convertedMode), result.modes.direct);
    }
}
