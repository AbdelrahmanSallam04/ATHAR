package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * ConcreteComponent of the all-beneficiaries report Decorator pattern.
 * Generates the base system-wide report header and beneficiary overview counts.
 */
public class BaseAllBeneficiariesReport implements IAllBeneficiariesReport {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Override
    public String generate(List<Beneficiary> beneficiaries) {
        List<Beneficiary> list = beneficiaries != null ? beneficiaries : List.of();

        long withActiveNeeds = 0;
        long fullyCovered = 0;
        for (Beneficiary b : list) {
            List<Need> needs = b.getNeeds() != null ? b.getNeeds() : List.of();
            long nonRejected = needs.stream().filter(n -> n.getStatus() != NeedStatus.REJECTED).count();
            long open = needs.stream()
                    .filter(n -> n.getStatus() == NeedStatus.PENDING || n.getStatus() == NeedStatus.APPROVED)
                    .count();
            if (open > 0) {
                withActiveNeeds++;
            } else if (nonRejected > 0) {
                fullyCovered++;
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("==================================================\n");
        sb.append("    ATHAR — ALL BENEFICIARIES IMPACT REPORT\n");
        sb.append("==================================================\n");
        sb.append("Generated           : ").append(DATE_FMT.format(LocalDateTime.now())).append("\n");
        sb.append("Total Beneficiaries : ").append(list.size()).append("\n");
        sb.append(String.format("Active / Covered    : %d with open needs | %d fully covered\n",
                withActiveNeeds, fullyCovered));
        sb.append("--------------------------------------------------\n");
        return sb.toString();
    }
}
