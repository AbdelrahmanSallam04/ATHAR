package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;

import java.util.List;

/**
 * Abstract Decorator base class for system-wide all-beneficiaries impact reports.
 * Holds a reference to the wrapped {@link IAllBeneficiariesReport} and delegates generation to it.
 */
public abstract class AllBeneficiariesReportDecorator implements IAllBeneficiariesReport {

    protected IAllBeneficiariesReport wrappedReport;

    public AllBeneficiariesReportDecorator(IAllBeneficiariesReport report) {
        this.wrappedReport = report;
    }

    @Override
    public String generate(List<Beneficiary> beneficiaries) {
        return wrappedReport != null ? wrappedReport.generate(beneficiaries) : "";
    }
}
