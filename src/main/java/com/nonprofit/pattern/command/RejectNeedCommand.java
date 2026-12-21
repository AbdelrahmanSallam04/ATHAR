package com.nonprofit.pattern.command;

import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;

/**
 * ConcreteCommand that rejects a PENDING beneficiary need and remembers previousStatus for undo.
 */
public class RejectNeedCommand implements IManagerCommand {

    private final Need need;
    private NeedStatus previousStatus;

    public RejectNeedCommand(Need need) {
        this.need = need;
    }

    @Override
    public void execute() {
        if (need == null) {
            throw new IllegalStateException("Cannot reject a null need.");
        }
        if (need.getStatus() != NeedStatus.PENDING) {
            throw new IllegalStateException("Only PENDING needs can be rejected (current status: " + need.getStatus() + ").");
        }
        this.previousStatus = need.getStatus();
        need.reject();
    }

    @Override
    public void undo() {
        if (need != null && previousStatus != null) {
            need.setStatus(previousStatus);
        }
    }

    @Override
    public String getDescription() {
        if (need == null) {
            return "Reject need";
        }
        return "Rejected need: " + need.getCategory().getDisplayName() + " â€” " + need.getSummary();
    }

    public Need getNeed() {
        return need;
    }
}
