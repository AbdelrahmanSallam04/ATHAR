package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.FinancialNeed;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;

import java.util.List;

/**
 * ConcreteDecorator that appends an impact and coverage summary to the report.
 */
public class CoverageSummaryDecorator extends ReportDecorator {

    public CoverageSummaryDecorator(IBeneficiaryReport report) {
        super(report);
    }

    @Override
    public String generate(Beneficiary beneficiary) {
        StringBuilder sb = new StringBuilder(super.generate(beneficiary));
        sb.append("\n[ Impact & Coverage Summary ]\n");
        if (beneficiary == null) {
            sb.append("  No beneficiary data available.\n");
            return sb.toString();
        }

        List<Need> needs = beneficiary.getNeeds() != null ? beneficiary.getNeeds() : List.of();

        int total = needs.size();
        long covered = needs.stream().filter(Need::isCovered).count();
        long approved = needs.stream().filter(n -> n.getStatus() == NeedStatus.APPROVED).count();
        long pending = needs.stream().filter(n -> n.getStatus() == NeedStatus.PENDING).count();
        long rejected = needs.stream().filter(n -> n.getStatus() == NeedStatus.REJECTED).count();

        double totalFinancialAid = needs.stream()
                .filter(FinancialNeed.class::isInstance)
                .map(FinancialNeed.class::cast)
                .filter(fn -> fn.getAllocatedAmount() != null)
                .mapToDouble(FinancialNeed::getAllocatedAmount)
                .sum();

        long activeNeeds = total - rejected;
        double coveragePct = activeNeeds > 0 ? (covered * 100.0) / activeNeeds : 0.0;

        sb.append(String.format("  Total Needs       : %d (Pending: %d, Approved: %d, Covered: %d, Rejected: %d)\n",
                total, pending, approved, covered, rejected));
        sb.append(String.format("  Financial Aid     : EGP %,.2f disbursed\n", totalFinancialAid));
        sb.append(String.format("  Coverage Rate     : %.1f%% of non-rejected needs covered\n", coveragePct));
        sb.append("========================================\n");
        return sb.toString();
    }
}
