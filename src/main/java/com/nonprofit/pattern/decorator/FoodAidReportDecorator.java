package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.FoodItem;
import com.nonprofit.model.FoodNeed;
import com.nonprofit.model.FoodType;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * ConcreteDecorator that appends food aid analytics across all beneficiaries:
 * food request counts, fulfillment rate of accepted food needs, units requested vs given,
 * and a breakdown by {@link FoodType}.
 */
public class FoodAidReportDecorator extends AllBeneficiariesReportDecorator {

    public FoodAidReportDecorator(IAllBeneficiariesReport report) {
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
        long unitsRequested = 0;
        long unitsGiven = 0;

        Comparator<FoodType> byName = Comparator.comparing(FoodType::getDisplayName);
        Map<FoodType, Long> requestedByType = new TreeMap<>(byName);
        Map<FoodType, Long> givenByType = new TreeMap<>(byName);

        for (Beneficiary b : list) {
            if (b.getNeeds() == null) continue;
            for (Need n : b.getNeeds()) {
                if (!(n instanceof FoodNeed fn)) continue;
                total++;
                unitsRequested += fn.getRequestedUnits();
                if (fn.getFoodType() != null) {
                    requestedByType.merge(fn.getFoodType(), (long) fn.getRequestedUnits(), Long::sum);
                }

                NeedStatus status = fn.getStatus() != null ? fn.getStatus() : NeedStatus.PENDING;
                switch (status) {
                    case PENDING -> pending++;
                    case APPROVED -> approvedAwaiting++;
                    case COVERED -> covered++;
                    case REJECTED -> rejected++;
                }

                if (fn.getAllocatedItems() != null) {
                    for (FoodItem item : fn.getAllocatedItems()) {
                        unitsGiven++;
                        if (item.getFoodType() != null) {
                            givenByType.merge(item.getFoodType(), 1L, Long::sum);
                        }
                    }
                }
            }
        }

        long accepted = approvedAwaiting + covered;
        double fulfilledOfAcceptedPct = accepted > 0 ? (covered * 100.0) / accepted : 0.0;

        sb.append("\n[ Food Aid Breakdown ]\n");
        if (total == 0) {
            sb.append("  No food requests recorded.\n");
            return sb.toString();
        }
        sb.append(String.format("  Food Requests           : %d (Accepted: %d, Fulfilled: %d, Pending: %d, Rejected: %d)\n",
                total, accepted, covered, pending, rejected));
        sb.append(String.format("  Fulfilled (of Accepted) : %d / %d (%.1f%%)\n",
                covered, accepted, fulfilledOfAcceptedPct));
        sb.append(String.format("  Units Requested / Given : %d requested | %d donated unit(s) distributed\n",
                unitsRequested, unitsGiven));
        sb.append("  By Food Type:\n");
        Set<FoodType> types = new TreeSet<>(byName);
        types.addAll(requestedByType.keySet());
        types.addAll(givenByType.keySet());
        for (FoodType type : types) {
            long req = requestedByType.getOrDefault(type, 0L);
            long giv = givenByType.getOrDefault(type, 0L);
            sb.append(String.format("    - %s: %d requested, %d given\n", type.getLabel(), req, giv));
        }
        return sb.toString();
    }
}
