package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;

import java.util.List;

/**
 * ConcreteDecorator that appends the beneficiary's requested needs section to the report.
 */
public class NeedsSectionDecorator extends ReportDecorator {

    public NeedsSectionDecorator(IBeneficiaryReport report) {
        super(report);
    }

    @Override
    public String generate(Beneficiary beneficiary) {
        StringBuilder sb = new StringBuilder(super.generate(beneficiary));
        sb.append("\n[ Requested Needs ]\n");
        if (beneficiary == null || beneficiary.getNeeds() == null || beneficiary.getNeeds().isEmpty()) {
            sb.append("  No needs recorded.\n");
            return sb.toString();
        }
        List<Need> needs = beneficiary.getNeeds();
        for (int i = 0; i < needs.size(); i++) {
            Need need = needs.get(i);
            String status = need.getStatus() != null ? need.getStatus().name() : NeedStatus.PENDING.name();
            sb.append(String.format("  %d. [%s] %s â€” %s\n",
                    i + 1, status, need.getCategory().getDisplayName(), need.getSummary()));
        }
        return sb.toString();
    }
}
