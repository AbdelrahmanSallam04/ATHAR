package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.ClothingItem;
import com.nonprofit.model.ClothingNeed;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.ClothingCategory;
import com.nonprofit.model.enums.NeedStatus;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * ConcreteDecorator that appends clothing aid analytics across all beneficiaries:
 * clothing request counts, fulfillment rate of accepted clothing needs, pieces requested vs given,
 * and a breakdown by {@link ClothingCategory}.
 */
public class ClothingAidReportDecorator extends AllBeneficiariesReportDecorator {

    public ClothingAidReportDecorator(IAllBeneficiariesReport report) {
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
        long piecesRequested = 0;
        long piecesGiven = 0;

        Map<ClothingCategory, Long> requestedByCategory = new EnumMap<>(ClothingCategory.class);
        Map<ClothingCategory, Long> givenByCategory = new EnumMap<>(ClothingCategory.class);

        for (Beneficiary b : list) {
            if (b.getNeeds() == null) continue;
            for (Need n : b.getNeeds()) {
                if (!(n instanceof ClothingNeed cn)) continue;
                total++;
                piecesRequested += cn.getRequestedUnits();
                if (cn.getClothingCategory() != null) {
                    requestedByCategory.merge(cn.getClothingCategory(), (long) cn.getRequestedUnits(), Long::sum);
                }

                NeedStatus status = cn.getStatus() != null ? cn.getStatus() : NeedStatus.PENDING;
                switch (status) {
                    case PENDING -> pending++;
                    case APPROVED -> approvedAwaiting++;
                    case COVERED -> covered++;
                    case REJECTED -> rejected++;
                }

                if (cn.getAllocatedItems() != null) {
                    for (ClothingItem item : cn.getAllocatedItems()) {
                        piecesGiven++;
                        if (item.getCategory() != null) {
                            givenByCategory.merge(item.getCategory(), 1L, Long::sum);
                        }
                    }
                }
            }
        }

        long accepted = approvedAwaiting + covered;
        double fulfilledOfAcceptedPct = accepted > 0 ? (covered * 100.0) / accepted : 0.0;

        sb.append("\n[ Clothing Aid Breakdown ]\n");
        if (total == 0) {
            sb.append("  No clothing requests recorded.\n");
            return sb.toString();
        }
        sb.append(String.format("  Clothing Requests       : %d (Accepted: %d, Fulfilled: %d, Pending: %d, Rejected: %d)\n",
                total, accepted, covered, pending, rejected));
        sb.append(String.format("  Fulfilled (of Accepted) : %d / %d (%.1f%%)\n",
                covered, accepted, fulfilledOfAcceptedPct));
        sb.append(String.format("  Pieces Requested / Given: %d requested | %d donated piece(s) distributed\n",
                piecesRequested, piecesGiven));
        sb.append("  By Clothing Category:\n");
        for (ClothingCategory cat : ClothingCategory.values()) {
            long req = requestedByCategory.getOrDefault(cat, 0L);
            long giv = givenByCategory.getOrDefault(cat, 0L);
            if (req > 0 || giv > 0) {
                sb.append(String.format("    - %s: %d requested, %d given\n", cat.getDisplayName(), req, giv));
            }
        }
        return sb.toString();
    }
}
