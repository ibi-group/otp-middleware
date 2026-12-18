package org.opentripplanner.middleware.models.legacyplan;

import jersey.repackaged.com.google.common.collect.Lists;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.opentripplanner.middleware.models.MonitoredTrip;
import org.opentripplanner.middleware.otp.OtpGraphQLVariables;
import org.opentripplanner.middleware.testutils.CommonTestUtils;
import org.opentripplanner.middleware.utils.DateTimeUtils;
import org.opentripplanner.middleware.utils.JsonUtils;

import java.io.IOException;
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

    @Test
    void canConvertOtp2ParamsObject() throws IOException {
        MonitoredTripLegacyPlan trip = JsonUtils.getPOJOFromJSON(
            CommonTestUtils.getTestResourceAsString("models/legacyplan/trip.json"),
            MonitoredTripLegacyPlan.class
        );

        OtpGraphQLVariables convertedParams = MonitoredTripLegacyPlanConverter.convert(trip.otp2QueryParams);

        // Basic query params should be preserved
        assertEquals(trip.otp2QueryParams.arriveBy, convertedParams.arriveBy);
        assertEquals(trip.otp2QueryParams.banned, convertedParams.banned);
        assertEquals(trip.otp2QueryParams.bikeReluctance, convertedParams.bikeReluctance);
        assertEquals(trip.otp2QueryParams.carReluctance, convertedParams.carReluctance);
        assertEquals(trip.otp2QueryParams.mobilityProfile, convertedParams.mobilityProfile);
        assertEquals(trip.otp2QueryParams.numItineraries, convertedParams.numItineraries);
        assertEquals(trip.otp2QueryParams.preferred, convertedParams.preferred);
        assertEquals(trip.otp2QueryParams.unpreferred, convertedParams.unpreferred);
        assertEquals(trip.otp2QueryParams.walkReluctance, convertedParams.walkReluctance);
        assertEquals(trip.otp2QueryParams.walkSpeed, convertedParams.walkSpeed);
        assertEquals(trip.otp2QueryParams.wheelchair, convertedParams.wheelchair);

        // These should be preserved too, but they are for reference only.
        assertEquals(trip.otp2QueryParams.date, convertedParams.date);
        assertEquals(trip.otp2QueryParams.time, convertedParams.time);

        // Origin and destination should be converted.
        assertEquals(trip.from.name, convertedParams.origin.label);
        assertEquals(trip.from.lat, convertedParams.origin.location.coordinate.latitude, 1e-6);
        assertEquals(trip.from.lon, convertedParams.origin.location.coordinate.longitude, 1e-6);

        assertEquals(trip.to.name, convertedParams.destination.label);
        assertEquals(trip.to.lat, convertedParams.destination.location.coordinate.latitude, 1e-6);
        assertEquals(trip.to.lon, convertedParams.destination.location.coordinate.longitude, 1e-6);

        // dateTime should be converted (we checked arriveBy cases and the time zone in another test).
        assertFalse(convertedParams.arriveBy);
        assertNotNull(convertedParams.dateTime.earliestDeparture);
        assertTrue(convertedParams.dateTime.earliestDeparture.startsWith("2025-09-02T15:43-"));
    }

    @Test
    void canConvertTripFromPOJO() throws IOException {
        MonitoredTripLegacyPlan trip = JsonUtils.getPOJOFromJSON(
            CommonTestUtils.getTestResourceAsString("models/legacyplan/trip.json"),
            MonitoredTripLegacyPlan.class
        );

        MonitoredTrip convertedTrip = MonitoredTripLegacyPlanConverter.convert(trip);

        // Basic trip fields should be preserved (not checking for mobility profile attributes yet)
        assertEquals(trip.id, convertedTrip.id);
        assertEquals(trip.arrivalVarianceMinutesThreshold, convertedTrip.arrivalVarianceMinutesThreshold);
        assertEquals(trip.departureVarianceMinutesThreshold, convertedTrip.departureVarianceMinutesThreshold);
        assertEquals(trip.leadTimeInMinutes, convertedTrip.leadTimeInMinutes);
        assertEquals(trip.excludeFederalHolidays, convertedTrip.excludeFederalHolidays);
        assertEquals(trip.friday, convertedTrip.friday);
        assertEquals(trip.isActive, convertedTrip.isActive);
        assertEquals(trip.isDeleted, convertedTrip.isDeleted);
        assertEquals(trip.monday, convertedTrip.monday);
        assertEquals(trip.notifyAtLeadingInterval, convertedTrip.notifyAtLeadingInterval);
        assertEquals(trip.notifyOnAlert, convertedTrip.notifyOnAlert);
        assertEquals(trip.notifyOnItineraryChange, convertedTrip.notifyOnItineraryChange);
        assertEquals(trip.snoozed, convertedTrip.snoozed);
        assertEquals(trip.saturday, convertedTrip.saturday);
        assertEquals(trip.thursday, convertedTrip.thursday);
        assertEquals(trip.tripName, convertedTrip.tripName);
        assertEquals(trip.tuesday, convertedTrip.tuesday);
        assertEquals(trip.userId, convertedTrip.userId);

        // For these fields, test for the same object reference, no need to check each field.
        assertEquals(trip.from, convertedTrip.from);
        assertEquals(trip.itinerary, convertedTrip.itinerary);
        assertEquals(trip.itineraryExistence, convertedTrip.itineraryExistence);
        assertEquals(trip.journeyState, convertedTrip.journeyState);
        assertEquals(trip.to, convertedTrip.to);

        // Origin, destination, date/time should be converted (we checked those in another test).
        assertEquals(trip.from.name, convertedTrip.otp2QueryParams.origin.label);
        assertTrue(convertedTrip.otp2QueryParams.dateTime.earliestDeparture.startsWith("2025-09-02T15:43-"));
    }
}
