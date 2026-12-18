package org.opentripplanner.middleware.models.legacyplan;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opentripplanner.middleware.models.MonitoredTrip;
import org.opentripplanner.middleware.persistence.Persistence;
import org.opentripplanner.middleware.testutils.CommonTestUtils;
import org.opentripplanner.middleware.testutils.OtpMiddlewareTestEnvironment;
import org.opentripplanner.middleware.utils.JsonUtils;

import java.io.IOException;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Tests overall trip migration code from using plan endpoint to planConnection.
 * The following environment variable must be set for these tests to run:
 * - RUN_E2E=true.
 */
public class MonitoredTripLegacyPlanConverterE2ETest extends OtpMiddlewareTestEnvironment {
    private static MonitoredTripLegacyPlan trip1;
    private static MonitoredTripLegacyPlan trip2;

    /**
     * Create Otp and Admin user accounts. Create Auth0 account for just the Otp users. If
     * an Auth0 account is created for the admin user it will fail because the email address already exists.
     */
    @BeforeAll
    static void setUp() throws IOException {
        assumeTrue(IS_END_TO_END);

        // Add trips to database from template with modifications
       trip1 = makeTrip(
            trip -> {
                trip.tripName = "Trip to migrate 1";
                trip.otp2QueryParams.fromPlace = "From Place 1::-12.34,45.67";
                trip.otp2QueryParams.date = "2025-10-04";
                trip.otp2QueryParams.time = "11:22";
            }
        );

        trip2 = makeTrip(
            trip -> {
                trip.tripName = "Trip to migrate 2";
            }
        );
    }

    /**
     * Delete the users if they were not already deleted during the test script.
     */
    @AfterAll
    static void tearDown() {
        assumeTrue(IS_END_TO_END);
        Persistence.monitoredTripsLegacyPlan.removeById(trip1.id);
        Persistence.monitoredTripsLegacyPlan.removeById(trip2.id);
    }

    private static @NonNull MonitoredTripLegacyPlan makeTrip(Consumer<MonitoredTripLegacyPlan> modifier) throws IOException {
        MonitoredTripLegacyPlan trip = JsonUtils.getPOJOFromJSON(
            CommonTestUtils.getTestResourceAsString("models/legacyplan/trip.json"),
            MonitoredTripLegacyPlan.class
        );
        trip.id = UUID.randomUUID().toString();
        modifier.accept(trip);
        Persistence.monitoredTripsLegacyPlan.create(trip);
        return trip;
    }

    @Test
    void canConvertTrips() {
        MonitoredTripLegacyPlanConverter.migrateAllTrips();

        MonitoredTrip convertedTrip1 = Persistence.monitoredTrips.getById(trip1.id);

        assertEquals(trip1.id, convertedTrip1.id);
        assertEquals(trip1.tripName, convertedTrip1.tripName);
        assertEquals("From Place 1", convertedTrip1.otp2QueryParams.origin.label);
        assertEquals(-12.34, convertedTrip1.otp2QueryParams.origin.location.coordinate.latitude, 0.001);
        assertEquals(45.67, convertedTrip1.otp2QueryParams.origin.location.coordinate.longitude, 0.001);
        assertTrue(convertedTrip1.otp2QueryParams.dateTime.earliestDeparture.startsWith("2025-10-04T11:22-"));

        MonitoredTrip convertedTrip2 = Persistence.monitoredTrips.getById(trip2.id);

        assertEquals(trip2.id, convertedTrip2.id);
        assertEquals(trip2.tripName, convertedTrip2.tripName);
        assertEquals("Marietta Transfer Center", convertedTrip2.otp2QueryParams.origin.label);
        assertTrue(convertedTrip2.otp2QueryParams.dateTime.earliestDeparture.startsWith("2025-09-02T15:43-"));
    }
}
