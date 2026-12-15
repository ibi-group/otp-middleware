package org.opentripplanner.middleware.models.legacyplan;

import org.opentripplanner.middleware.otp.OtpGraphQLVariables;
import org.opentripplanner.middleware.otp.graphql.PlanDateTimeInput;
import org.opentripplanner.middleware.utils.DateTimeUtils;

import java.time.ZonedDateTime;

public class MonitoredTripLegacyPlanConverter {
    public static OtpGraphQLVariables convert(OtpGraphQLVariablesLegacyPlan legacyVariables) {
        OtpGraphQLVariables converted = new OtpGraphQLVariables();
        converted.dateTime = new PlanDateTimeInput();
        // TODO Refactor reuse code
        ZonedDateTime zonedDateTime = DateTimeUtils.makeOtpPlanConnectionZonedDateTime(legacyVariables.date, legacyVariables.time);
        String dateTimeValue = DateTimeUtils.getStringFromDate(zonedDateTime.toOffsetDateTime(), DateTimeUtils.OTP_DATETIME_FORMAT_PATTERN);
        if (legacyVariables.arriveBy) {
            converted.dateTime.latestArrival = dateTimeValue;
        } else {
            converted.dateTime.earliestDeparture = dateTimeValue;
        }

        return converted;
    }
}
