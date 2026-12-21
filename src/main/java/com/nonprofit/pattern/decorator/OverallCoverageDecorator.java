package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;

import java.util.List;

/**
 * ConcreteDecorator that appends organization-wide need decision and fulfillment coverage metrics:
 * accepted needs & percentage, rejected needs & percentage, pending needs & percentage,
 * fulfilled needs out of accepted needs only, and overall non-rejected coverage percentage.
 */
public class OverallCoverageDecorator extends AllBeneficiariesReportDecorator {

    public OverallCoverageDecorator(IAllBeneficiariesReport report) {
        super(report);
    }

    @Override
    public String generate(List<Beneficiary> beneficiaries) {
        StringBuilder sb = new StringBuilder(super.generate(beneficiaries));
        List<Beneficiary> list = beneficiaries != null ? beneficiaries : List.of();

        long total = 0;
        long pending = 0;
        long approvedAwaiting = 0;
        long covered = 0;
        long rejected = 0;

        for (Beneficiary b : list) {
            if (b.getNeeds() == null) continue;
            for (Need n : b.getNeeds()) {
                total++;
                NeedStatus status = n.getStatus() != null ? n.getStatus() : NeedStatus.PENDING;
                switch (status) {
                    case PENDING -> pending++;
                    case APPROVED -> approvedAwaiting++;
                    case COVERED -> covered++;
                    case REJECTED -> rejected++;
                }
            }
        }

        // Accepted includes both currently APPROVED (awaiting fulfillment) and already COVERED needs
        long accepted = approvedAwaiting + covered;
        long nonRejected = total - rejected;

        double acceptedPct = pct(accepted, total);
        double rejectedPct = pct(rejected, total);
        double pendingPct = pct(pending, total);
        double fulfilledOfAcceptedPct = pct(covered, accepted);
        double overallCoveragePct = pct(covered, nonRejected);

        sb.append("\n[ Overall Coverage & Need Decisions ]\n");
        if (total == 0) {
            sb.append("  No beneficiary needs recorded in the system.\n");
            return sb.toString();
        }
        sb.append(String.format("  Total Requests          : %d\n", total));
        sb.append(String.format("  Accepted Needs          : %d (%.1f%% of total)\n", accepted, acceptedPct));
        sb.append(String.format("  Rejected Needs          : %d (%.1f%% of total)\n", rejected, rejectedPct));
        sb.append(String.format("  Pending Review          : %d (%.1f%% of total)\n", pending, pendingPct));
        sb.append(String.format("  Fulfilled (of Accepted) : %d / %d (%.1f%% of accepted | %d awaiting fulfillment)\n",
                covered, accepted, fulfilledOfAcceptedPct, approvedAwaiting));
        sb.append(String.format("  Overall System Coverage : %.1f%% (%d / %d non-rejected needs covered)\n",
                overallCoveragePct, covered, nonRejected));
        return sb.toString();
    }

    private static double pct(long part, long whole) {
        return whole > 0 ? (part * 100.0) / whole : 0.0;
    }
}
