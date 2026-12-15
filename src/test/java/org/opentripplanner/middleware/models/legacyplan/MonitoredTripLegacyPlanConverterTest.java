package org.opentripplanner.middleware.models.legacyplan;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.opentripplanner.middleware.utils.DateTimeUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class MonitoredTripLegacyPlanConverterTest {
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
        String dateTimeValue;
        if (isArriveBy) {
            assertNotNull(result.dateTime.latestArrival);
            dateTimeValue = result.dateTime.latestArrival;
        } else {
            assertNotNull(result.dateTime.earliestDeparture);
            dateTimeValue = result.dateTime.earliestDeparture;
        }
        assertEquals(DateTimeUtils.getStringFromDate(
            DateTimeUtils.makeOtpZonedDateTime(
                legacyVariables.date, legacyVariables.time).toOffsetDateTime(),
                DateTimeUtils.OTP_DATETIME_FORMAT_PATTERN
            ),
            dateTimeValue
        );
    }
}
