package com.nonprofit.pattern.command;

import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;

/**
 * ConcreteCommand that approves a PENDING beneficiary need and remembers previousStatus for undo.
 */
public class ApproveNeedCommand implements IManagerCommand {

    private final Need need;
    private NeedStatus previousStatus;

    public ApproveNeedCommand(Need need) {
        this.need = need;
    }

    @Override
    public void execute() {
        if (need == null) {
            throw new IllegalStateException("Cannot approve a null need.");
        }
        if (need.getStatus() != NeedStatus.PENDING) {
            throw new IllegalStateException("Only PENDING needs can be approved (current status: " + need.getStatus() + ").");
        }
        this.previousStatus = need.getStatus();
        need.approve();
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
            return "Approve need";
        }
        return "Approved need: " + need.getCategory().getDisplayName() + " â€” " + need.getSummary();
    }

    public Need getNeed() {
        return need;
    }
}
