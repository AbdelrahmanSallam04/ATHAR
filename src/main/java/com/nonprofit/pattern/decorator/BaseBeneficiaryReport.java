package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;

/**
 * ConcreteComponent of the Decorator pattern.
 * Generates the base header section of a beneficiary impact report.
 */
public class BaseBeneficiaryReport implements IBeneficiaryReport {

    @Override
    public String generate(Beneficiary beneficiary) {
        if (beneficiary == null) {
            return "=== Beneficiary Impact Report ===\nNo beneficiary selected.\n";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("========================================\n");
        sb.append("      BENEFICIARY IMPACT REPORT\n");
        sb.append("========================================\n");
        sb.append("Name    : ").append(beneficiary.getName() != null ? beneficiary.getName() : "—").append("\n");
        sb.append("Contact : ").append(beneficiary.getContactInfo() != null ? beneficiary.getContactInfo() : "—").append("\n");
        if (beneficiary.getId() != null) {
            sb.append("ID      : #").append(beneficiary.getId()).append("\n");
        }
        sb.append("----------------------------------------\n");
        return sb.toString();
    }
}
