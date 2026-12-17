package org.opentripplanner.middleware.models.legacyplan;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

/** Describes a transport mode for OTP GraphQL */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class OtpGraphQLTransportModeLegacyPlan {
    /** A mode such as WALK, BUS, BIKE */
    public String mode;

    /** Optional qualifier such as RENT for bike or other vehicle rentals. */
    public String qualifier;

    public OtpGraphQLTransportModeLegacyPlan() {
        // Default constructor for deserialization
    }

    public OtpGraphQLTransportModeLegacyPlan(String mode, String qualifier) {
        this.mode = mode;
        this.qualifier = qualifier;
    }

    @Override
    public String toString() {
        return mode + (qualifier != null ? "_" + qualifier : "");
    }
}
