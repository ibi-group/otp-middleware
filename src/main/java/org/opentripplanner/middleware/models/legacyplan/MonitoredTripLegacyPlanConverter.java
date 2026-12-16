package org.opentripplanner.middleware.models.legacyplan;

import org.opentripplanner.middleware.otp.OtpGraphQLVariables;
import org.opentripplanner.middleware.utils.DateTimeUtils;

public class MonitoredTripLegacyPlanConverter {
    public static OtpGraphQLVariables convert(OtpGraphQLVariablesLegacyPlan legacyVariables) {
        OtpGraphQLVariables converted = new OtpGraphQLVariables();
        converted.dateTime = DateTimeUtils.getDateTime(legacyVariables.date, legacyVariables.time, legacyVariables.arriveBy);
        return converted;
    }
}
