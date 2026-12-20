package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;

/**
 * Component interface of the Decorator pattern for beneficiary impact reports.
 * Aligns with the Beneficiaries namespace in the UML class diagram.
 */
public interface IBeneficiaryReport {
    String generate(Beneficiary beneficiary);
}
