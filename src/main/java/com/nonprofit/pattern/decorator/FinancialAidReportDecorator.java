package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.FinancialNeed;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;

import java.util.List;

/**
 * ConcreteDecorator that appends financial aid analytics across all beneficiaries:
 * financial request counts, acceptance/fulfillment rates, and total EGP requested vs disbursed.
 */
public class FinancialAidReportDecorator extends AllBeneficiariesReportDecorator {

    public FinancialAidReportDecorator(IAllBeneficiariesReport report) {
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
        double totalRequestedEgp = 0.0;
        double acceptedRequestedEgp = 0.0;
        double totalDisbursedEgp = 0.0;

        for (Beneficiary b : list) {
            if (b.getNeeds() == null) continue;
            for (Need n : b.getNeeds()) {
                if (!(n instanceof FinancialNeed fn)) continue;
                total++;
                totalRequestedEgp += fn.getRequestedAmount();
                NeedStatus status = fn.getStatus() != null ? fn.getStatus() : NeedStatus.PENDING;
                switch (status) {
                    case PENDING -> pending++;
                    case APPROVED -> {
                        approvedAwaiting++;
                        acceptedRequestedEgp += fn.getRequestedAmount();
                    }
                    case COVERED -> {
                        covered++;
                        acceptedRequestedEgp += fn.getRequestedAmount();
                    }
                    case REJECTED -> rejected++;
                }
                if (fn.getAllocatedAmount() != null) {
                    totalDisbursedEgp += fn.getAllocatedAmount();
                }
            }
        }

        long accepted = approvedAwaiting + covered;
        double fulfilledOfAcceptedPct = accepted > 0 ? (covered * 100.0) / accepted : 0.0;
        double disbursedOfAcceptedPct = acceptedRequestedEgp > 0
                ? (totalDisbursedEgp * 100.0) / acceptedRequestedEgp : 0.0;

        sb.append("\n[ Financial Aid Breakdown ]\n");
        if (total == 0) {
            sb.append("  No financial requests recorded.\n");
            return sb.toString();
        }
        sb.append(String.format("  Financial Requests      : %d (Accepted: %d, Fulfilled: %d, Pending: %d, Rejected: %d)\n",
                total, accepted, covered, pending, rejected));
        sb.append(String.format("  Fulfilled (of Accepted) : %d / %d (%.1f%%)\n",
                covered, accepted, fulfilledOfAcceptedPct));
        sb.append(String.format("  Total EGP Requested     : EGP %,.2f (Accepted: EGP %,.2f)\n",
                totalRequestedEgp, acceptedRequestedEgp));
        sb.append(String.format("  Total EGP Disbursed     : EGP %,.2f (%.1f%% of accepted EGP)\n",
                totalDisbursedEgp, disbursedOfAcceptedPct));
        return sb.toString();
    }
}
