package com.nonprofit.pattern.decorator;

import com.nonprofit.model.Beneficiary;

/**
 * Abstract Decorator base class for beneficiary impact reports.
 * Holds a reference to the wrapped {@link IBeneficiaryReport} and delegates generation to it.
 */
public abstract class ReportDecorator implements IBeneficiaryReport {

    protected IBeneficiaryReport wrappedReport;

    public ReportDecorator(IBeneficiaryReport report) {
        this.wrappedReport = report;
    }

    @Override
    public String generate(Beneficiary beneficiary) {
        return wrappedReport != null ? wrappedReport.generate(beneficiary) : "";
    }
}
