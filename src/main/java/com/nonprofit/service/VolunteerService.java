package com.nonprofit.service;

import com.nonprofit.model.Availability;
import com.nonprofit.model.Volunteer;
import com.nonprofit.model.VolunteerTicket;
import com.nonprofit.repository.VolunteerRepository;
import com.nonprofit.util.UserSession;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Volunteer profiles: skills, preferences, availability and logged hours. */
public class VolunteerService {

    /** What volunteers can prefer: the event types, worded as Event.getTypeLabel(). */
    public static final List<String> EVENT_TYPES = List.of("Fundraiser", "Workshop", "Outreach program");

    private final VolunteerRepository volunteerRepository = new VolunteerRepository();

    /** The logged-in volunteer, or null if someone else is logged in. */
    public Volunteer getSessionVolunteer() {
        return UserSession.getCurrentUser() instanceof Volunteer volunteer ? volunteer : null;
    }

    /** Every volunteer, by name. */
    public List<Volunteer> getVolunteers() {
        return volunteerRepository.findAll();
    }

    /** The logged-in volunteer as saved in the database now (e.g. with the latest hours). */
    public Volunteer reloadSessionVolunteer() {
        Volunteer fresh = volunteerRepository.findById(requireVolunteer().getId());
        if (fresh == null) {
            throw new IllegalStateException("Your account could not be found.");
        }
        UserSession.setCurrentUser(fresh);
        return fresh;
    }

    /** The logged-in volunteer's hours per event, latest first. */
    public List<VolunteerTicket> getLoggedHours() {
        return volunteerRepository.findLoggedHours(requireVolunteer().getId());
    }

    /** Saves the logged-in volunteer's skills, preferences and availability. */
    public Volunteer updateProfile(Collection<String> skills, Collection<String> preferences,
                                   Set<Availability> availability) {
        Volunteer updated = volunteerRepository.updateProfile(
                requireVolunteer().getId(), skills, preferences, availability);
        UserSession.setCurrentUser(updated);
        return updated;
    }

    private Volunteer requireVolunteer() {
        Volunteer volunteer = getSessionVolunteer();
        if (volunteer == null) {
            throw new IllegalStateException("Only volunteers have a volunteer profile.");
        }
        return volunteer;
    }
}
