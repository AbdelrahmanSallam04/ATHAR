package com.nonprofit.pattern.factory.event;

import com.nonprofit.model.Event;
import com.nonprofit.model.OutreachProgram;

/**
 * Concrete creator that produces OutreachProgram events.
 * Holds the target area and passes it to the event it creates.
 */
public class OutreachProgramCreator extends EventCreator {

    private final String targetArea;

    public OutreachProgramCreator(String targetArea) {
        this.targetArea = targetArea;
    }

    @Override
    protected Event createEvent() {
        return new OutreachProgram(required(targetArea, "Target area is required for an outreach program."));
    }
}
