package org.opentripplanner.middleware.models.legacyplan;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.opentripplanner.middleware.models.ItineraryExistence;
import org.opentripplanner.middleware.models.MobilityProfileLite;
import org.opentripplanner.middleware.models.Model;
import org.opentripplanner.middleware.models.OtpUser;
import org.opentripplanner.middleware.models.RelatedUser;
import org.opentripplanner.middleware.otp.response.Itinerary;
import org.opentripplanner.middleware.otp.response.Place;
import org.opentripplanner.middleware.tripmonitor.JourneyState;

import java.util.ArrayList;
import java.util.List;

/**
 * Data structure for monitored trips on the legacy plan endpoint.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class MonitoredTripLegacyPlan extends Model {

    public static final String USER_ID_FIELD_NAME = "userId";

    /**
     * Mongo Id of the {@link OtpUser} who owns this monitored trip.
     */
    public String userId;

    /**
     * Name given to the trip by the user
     */
    public String tripName;

    /**
     * From and to locations for the stored trip.
     */
    public Place from;
    public Place to;

    /**
     * The number of minutes prior to a trip taking place that the status should be checked.
     */
    public int leadTimeInMinutes;

    /**
     * Specify if the monitored trip should be checked on this day
     */
    public boolean monday;

    /**
     * Specify if the monitored trip should be checked on this day
     */
    public boolean tuesday;

    /**
     * Specify if the monitored trip should be checked on this day
     */
    public boolean wednesday;

    /**
     * Specify if the monitored trip should be checked on this day
     */
    public boolean thursday;

    /**
     * Specify if the monitored trip should be checked on this day
     */
    public boolean friday;

    /**
     * Specify if the monitored trip should be checked on this day
     */
    public boolean saturday;

    /**
     * Specify if the monitored trip should be checked on this day
     */
    public boolean sunday;

    /**
     * Specify if the monitored trip should be checked on a US federal holiday.
     */
    //TODO define US federal holiday source
    public boolean excludeFederalHolidays;

    /**
     * Specify if the monitored trip is active. If true, the trip will be checked.
     */
    public boolean isActive = true;

    /**
     * Whether to snooze the active or upcoming trip. This is reset upon advancing to the next possible trip date in the
     * CheckMonitoredTrip job.
     */
    public boolean snoozed = false;

    /**
     * GraphQL query parameters for OTP.
     */
    public OtpGraphQLVariablesLegacyPlan otp2QueryParams = new OtpGraphQLVariablesLegacyPlan();

    /**
     * The trip's itinerary
     */
    public Itinerary itinerary;

    /**
     * Whether to notify the user if an alert is present on monitored trip.
     */
    public boolean notifyOnAlert = true;

    /**
     * Threshold in minutes for a departure time variance (absolute value) to trigger a notification.
     * -1 indicates that a change in the departure time will not trigger a notification.
     */
    public int departureVarianceMinutesThreshold = 15;

    /**
     * Threshold in minutes for an arrival time variance (absolute value) to trigger a notification.
     * -1 indicates that a change in the arrival time will not trigger a notification.
     */
    public int arrivalVarianceMinutesThreshold = 15;

    /**
     * Whether to notify the user if the itinerary details (routes or stops used) change for monitored trip.
     */
    public boolean notifyOnItineraryChange = true;

    /**
     * Records the last itinerary existence check results for this trip. This keeps a record of the latest checks on
     * whether an itinerary was possible on a certain day of the week.
     */
    public ItineraryExistence itineraryExistence;

    public JourneyState journeyState = new JourneyState();

    /**
     * Whether to notify the user when the monitoring of this trip starts.
     */
    public boolean notifyAtLeadingInterval = true;

    public MobilityProfileLite primary;
    public RelatedUser companion;
    public List<RelatedUser> observers = new ArrayList<>();

    /**
     * The number of attempts made to obtain a trip's itinerary from OTP which matches this trip.
     */
    public int attemptsToGetMatchingItinerary;

    /** Serves as a temporary reference for itinerary matching during rerouting, null otherwise. */
    public Itinerary reroutedItinerary;

    /** Flag for soft-deleted entries (for reporting purposes only), should be omitted in Mongo unless true. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public Boolean isDeleted;
}
