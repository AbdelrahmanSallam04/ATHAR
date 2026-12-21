package com.nonprofit.model;

import com.nonprofit.pattern.command.ApproveNeedCommand;
import com.nonprofit.pattern.command.CancelDonationCommand;
import com.nonprofit.pattern.command.ChangeNeedStatusCommand;
import com.nonprofit.pattern.command.CommandInvoker;
import com.nonprofit.pattern.command.FulfillNeedCommand;
import com.nonprofit.pattern.command.ReceiveDonationCommand;
import com.nonprofit.pattern.command.RejectNeedCommand;
import com.nonprofit.model.enums.NeedStatus;
import com.nonprofit.pattern.decorator.IAllBeneficiariesReport;
import com.nonprofit.pattern.decorator.IBeneficiaryReport;
import com.nonprofit.pattern.template.donation.Donation;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import java.util.ArrayList;
import java.util.List;

/**
 * BeneficiaryManager entity extending User.
 * Evaluates beneficiary needs and fulfills them via the Command pattern,
 * and generates customizable impact reports via the Decorator pattern.
 */
@Entity
@Table(name = "beneficiary_managers")
public class BeneficiaryManager extends User {

    @Transient
    private List<Beneficiary> beneficiaries = new ArrayList<>();

    @Transient
    private CommandInvoker invoker = new CommandInvoker();

    public BeneficiaryManager() {
        super();
        setRole("BENEFICIARY_MANAGER");
    }

    public BeneficiaryManager(String name, String contactInfo, String passwordHash) {
        super(name, contactInfo, passwordHash, "BENEFICIARY_MANAGER");
    }

    /** Approves a PENDING beneficiary need via {@link ApproveNeedCommand}. */
    public void approveNeed(Beneficiary beneficiary, Need need) {
        trackBeneficiary(beneficiary);
        getInvoker().executeCommand(new ApproveNeedCommand(need));
    }

    /** Rejects a PENDING beneficiary need via {@link RejectNeedCommand}. */
    public void rejectNeed(Beneficiary beneficiary, Need need) {
        trackBeneficiary(beneficiary);
        getInvoker().executeCommand(new RejectNeedCommand(need));
    }

    /** Changes a beneficiary need's status via {@link ChangeNeedStatusCommand}. */
    public void changeNeedStatus(Beneficiary beneficiary, Need need,
                                 NeedStatus targetStatus, OrganizationFund fund) {
        trackBeneficiary(beneficiary);
        getInvoker().executeCommand(new ChangeNeedStatusCommand(need, targetStatus, fund));
    }

    /** Fulfills an APPROVED FinancialNeed using {@link OrganizationFund}. */
    public void fulfillFinancialNeed(Beneficiary beneficiary, FinancialNeed need,
                                     OrganizationFund fund, double amount) {
        trackBeneficiary(beneficiary);
        getInvoker().executeCommand(FulfillNeedCommand.forFinancial(need, fund, amount));
    }

    /** Fulfills an APPROVED FoodNeed using AVAILABLE {@link FoodItem}s. */
    public void fulfillFoodNeed(Beneficiary beneficiary, FoodNeed need, List<FoodItem> items) {
        trackBeneficiary(beneficiary);
        getInvoker().executeCommand(FulfillNeedCommand.forFood(need, items));
    }

    /** Fulfills an APPROVED ClothingNeed using AVAILABLE {@link ClothingItem}s. */
    public void fulfillClothingNeed(Beneficiary beneficiary, ClothingNeed need, List<ClothingItem> items) {
        trackBeneficiary(beneficiary);
        getInvoker().executeCommand(FulfillNeedCommand.forClothing(need, items));
    }

    /** Marks an incoming in-kind donation as RECEIVED and its items AVAILABLE via {@link ReceiveDonationCommand}. */
    public void receiveDonation(Donation donation) {
        getInvoker().executeCommand(new ReceiveDonationCommand(donation));
    }

    /** Cancels an incoming in-kind donation via {@link CancelDonationCommand}. */
    public void cancelDonation(Donation donation) {
        getInvoker().executeCommand(new CancelDonationCommand(donation));
    }

    /** Generates an individual report using the provided {@link IBeneficiaryReport} decorator chain. */
    public String generateReport(Beneficiary beneficiary, IBeneficiaryReport report) {
        if (report == null) {
            throw new IllegalArgumentException("Report generator cannot be null.");
        }
        return report.generate(beneficiary);
    }

    /** Generates a system-wide report using the provided {@link IAllBeneficiariesReport} decorator chain. */
    public String generateAllBeneficiariesReport(List<Beneficiary> beneficiaries, IAllBeneficiariesReport report) {
        if (report == null) {
            throw new IllegalArgumentException("All-beneficiaries report generator cannot be null.");
        }
        return report.generate(beneficiaries != null ? beneficiaries : List.of());
    }

    /** Undoes the most recent command executed by this manager. */
    public void undoLastAction() {
        getInvoker().undoLast();
    }

    private void trackBeneficiary(Beneficiary beneficiary) {
        if (beneficiary != null && !beneficiaries.contains(beneficiary)) {
            beneficiaries.add(beneficiary);
        }
    }

    public List<Beneficiary> getBeneficiaries() {
        return beneficiaries;
    }

    public void setBeneficiaries(List<Beneficiary> beneficiaries) {
        this.beneficiaries = beneficiaries != null ? beneficiaries : new ArrayList<>();
    }

    public CommandInvoker getInvoker() {
        if (invoker == null) {
            invoker = new CommandInvoker();
        }
        return invoker;
    }

    public void setInvoker(CommandInvoker invoker) {
        this.invoker = invoker != null ? invoker : new CommandInvoker();
    }
}
