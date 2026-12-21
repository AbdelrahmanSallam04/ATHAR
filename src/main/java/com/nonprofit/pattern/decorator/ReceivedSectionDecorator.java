package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.Need;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * ConcreteDecorator that appends the aid/items received by the beneficiary
 * directly from their fulfilled {@link Need}s (polymorphically via {@link Need#getFulfillmentSummary()}).
 */
public class ReceivedSectionDecorator extends ReportDecorator {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public ReceivedSectionDecorator(IBeneficiaryReport report) {
        super(report);
    }

    @Override
    public String generate(Beneficiary beneficiary) {
        StringBuilder sb = new StringBuilder(super.generate(beneficiary));
        sb.append("\n[ Received Aid & Items ]\n");
        if (beneficiary == null || beneficiary.getFulfilledNeeds().isEmpty()) {
            sb.append("  No aid received yet.\n");
            return sb.toString();
        }
        List<Need> fulfilled = beneficiary.getFulfilledNeeds();
        for (int i = 0; i < fulfilled.size(); i++) {
            Need need = fulfilled.get(i);
            String dateStr = need.getFulfilledAt() != null ? DATE_FMT.format(need.getFulfilledAt()) : "—";
            sb.append(String.format("  %d. [%s] %s | Given: %s\n",
                    i + 1,
                    need.getCategory().getDisplayName(),
                    need.getFulfillmentSummary(),
                    dateStr));
        }
        return sb.toString();
    }
}
