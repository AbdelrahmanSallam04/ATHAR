package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;

import java.util.List;

/**
 * Component interface of the Decorator pattern for system-wide all-beneficiaries impact reports.
 * Separate from {@link IBeneficiaryReport} (which models individual beneficiary reports).
 */
public interface IAllBeneficiariesReport {
    String generate(List<Beneficiary> beneficiaries);
}
