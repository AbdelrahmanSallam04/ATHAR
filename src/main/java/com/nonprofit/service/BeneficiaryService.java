package com.nonprofit.service;

import com.nonprofit.model.Beneficiary;
import com.nonprofit.model.BeneficiaryManager;
import com.nonprofit.model.enums.ClothingCategory;
import com.nonprofit.model.ClothingItem;
import com.nonprofit.model.ClothingNeed;
import com.nonprofit.model.enums.ClothingSize;
import com.nonprofit.model.FinancialNeed;
import com.nonprofit.model.FoodItem;
import com.nonprofit.model.FoodNeed;
import com.nonprofit.model.enums.FoodType;
import com.nonprofit.model.enums.GenderCategory;
import com.nonprofit.model.Need;
import com.nonprofit.model.enums.NeedStatus;
import com.nonprofit.model.OrganizationFund;
import com.nonprofit.pattern.command.ApproveNeedCommand;
import com.nonprofit.pattern.command.CancelDonationCommand;
import com.nonprofit.pattern.command.ChangeNeedStatusCommand;
import com.nonprofit.pattern.command.FulfillNeedCommand;
import com.nonprofit.pattern.command.IManagerCommand;
import com.nonprofit.pattern.command.ReceiveDonationCommand;
import com.nonprofit.pattern.command.RejectNeedCommand;
import com.nonprofit.pattern.decorator.BaseAllBeneficiariesReport;
import com.nonprofit.pattern.decorator.BaseBeneficiaryReport;
import com.nonprofit.pattern.decorator.ClothingAidReportDecorator;
import com.nonprofit.pattern.decorator.CoverageSummaryDecorator;
import com.nonprofit.pattern.decorator.FinancialAidReportDecorator;
import com.nonprofit.pattern.decorator.FoodAidReportDecorator;
import com.nonprofit.pattern.decorator.IAllBeneficiariesReport;
import com.nonprofit.pattern.decorator.IBeneficiaryReport;
import com.nonprofit.pattern.decorator.NeedsSectionDecorator;
import com.nonprofit.pattern.decorator.OverallCoverageDecorator;
import com.nonprofit.pattern.decorator.ReceivedSectionDecorator;
import com.nonprofit.pattern.template.donation.Donation;
import com.nonprofit.repository.BeneficiaryRepository;
import com.nonprofit.repository.OrganizationFundRepository;
import com.nonprofit.util.UserSession;
import org.hibernate.Hibernate;

import java.util.List;
import java.util.Optional;

/**
 * Service layer coordinating Beneficiary Management, polymorphic Need subclasses,
 * Donation intake, and UML patterns (Command + Decorator).
 */
public class BeneficiaryService {

    private final BeneficiaryRepository repository;
    private final OrganizationFundRepository fundRepository;
    private final BeneficiaryManager manager;

    public BeneficiaryService() {
        this(new BeneficiaryRepository(), new OrganizationFundRepository(), resolveManager());
    }

    public BeneficiaryService(BeneficiaryRepository repository,
                              OrganizationFundRepository fundRepository,
                              BeneficiaryManager manager) {
        this.repository = repository;
        this.fundRepository = fundRepository;
        this.manager = manager != null ? manager : new BeneficiaryManager();
    }

    private static BeneficiaryManager resolveManager() {
        if (UserSession.getCurrentUser() instanceof BeneficiaryManager bm) {
            return bm;
        }
        return new BeneficiaryManager();
    }

    // ─── Queries ──────────────────────────────────────────────────────────────

    public List<Beneficiary> getAllBeneficiaries() {
        List<Beneficiary> all = repository.findAllWithDetails();
        manager.setBeneficiaries(all);
        return all;
    }

    public Optional<Beneficiary> getBeneficiaryDetails(Long beneficiaryId) {
        return repository.findByIdWithDetails(beneficiaryId);
    }

    public OrganizationFund getOrganizationFund() {
        return fundRepository.getFund();
    }

    public List<Donation> getIncomingInKindDonations() {
        return repository.findIncomingInKindDonations();
    }

    public void markDonationReceived(Donation donation) {
        if (donation == null || donation.getDonationId() == null) {
            throw new IllegalArgumentException("Please select a valid incoming donation.");
        }
        manager.receiveDonation(donation);
        try {
            repository.markInKindDonationReceived(donation.getDonationId());
        } catch (RuntimeException e) {
            manager.undoLastAction();
            throw e;
        }
    }

    public void cancelDonation(Donation donation) {
        if (donation == null || donation.getDonationId() == null) {
            throw new IllegalArgumentException("Please select a valid incoming donation.");
        }
        manager.cancelDonation(donation);
        try {
            repository.cancelInKindDonation(donation.getDonationId());
        } catch (RuntimeException e) {
            manager.undoLastAction();
            throw e;
        }
    }

    public List<FoodItem> getAvailableFoodItems(FoodType filterType) {
        return repository.findAvailableFoodItems(filterType);
    }

    public List<ClothingItem> getAvailableClothingItems(ClothingCategory category,
                                                        GenderCategory gender,
                                                        ClothingSize size) {
        return repository.findAvailableClothingItems(category, gender, size);
    }

    // ─── Structured Beneficiary Need Requests (Polymorphic Need Subclasses) ──

    public FinancialNeed submitFinancialNeed(Beneficiary beneficiary, double amountEGP, String description) {
        validateBeneficiary(beneficiary);
        if (amountEGP <= 0) {
            throw new IllegalArgumentException("Requested amount must be greater than 0 EGP.");
        }
        FinancialNeed need = new FinancialNeed(amountEGP, description);
        FinancialNeed saved = (FinancialNeed) repository.saveNeed(beneficiary.getId(), need);
        attachInMemoryIfInitialized(beneficiary, saved);
        return saved;
    }

    public FoodNeed submitFoodNeed(Beneficiary beneficiary, FoodType foodType, int units, String description) {
        validateBeneficiary(beneficiary);
        if (foodType == null) {
            throw new IllegalArgumentException("Please choose a food type.");
        }
        if (units <= 0) {
            throw new IllegalArgumentException("Requested units must be at least 1.");
        }
        FoodNeed need = new FoodNeed(foodType, units, description);
        FoodNeed saved = (FoodNeed) repository.saveNeed(beneficiary.getId(), need);
        attachInMemoryIfInitialized(beneficiary, saved);
        return saved;
    }

    public ClothingNeed submitClothingNeed(Beneficiary beneficiary, ClothingCategory category,
                                           GenderCategory gender, ClothingSize size,
                                           int units, String description) {
        validateBeneficiary(beneficiary);
        if (category == null || gender == null || size == null) {
            throw new IllegalArgumentException("Please select clothing category, gender, and size.");
        }
        if (units <= 0) {
            throw new IllegalArgumentException("Requested units must be at least 1.");
        }
        ClothingNeed need = new ClothingNeed(category, gender, size, units, description);
        ClothingNeed saved = (ClothingNeed) repository.saveNeed(beneficiary.getId(), need);
        attachInMemoryIfInitialized(beneficiary, saved);
        return saved;
    }

    private static void attachInMemoryIfInitialized(Beneficiary beneficiary, Need saved) {
        if (Hibernate.isInitialized(beneficiary.getNeeds())) {
            beneficiary.requestNeed(saved);
        } else {
            saved.setBeneficiary(beneficiary);
        }
    }

    private static void validateBeneficiary(Beneficiary beneficiary) {
        if (beneficiary == null || beneficiary.getId() == null) {
            throw new IllegalArgumentException("Valid beneficiary account is required.");
        }
    }

    // ─── Manager Actions (Two-Step Command Pattern) ──────────────────────────

    /** Step 1: Approve a PENDING need so it stays open and eligible for fulfillment. */
    public void approveNeed(Beneficiary beneficiary, Need need) {
        if (need == null || need.getId() == null) {
            throw new IllegalArgumentException("Please select a valid need.");
        }
        manager.approveNeed(beneficiary, need);
        try {
            repository.updateNeedStatus(need.getId(), need.getStatus());
        } catch (RuntimeException e) {
            manager.undoLastAction();
            throw e;
        }
    }

    /** Reject a PENDING need. */
    public void rejectNeed(Beneficiary beneficiary, Need need) {
        if (need == null || need.getId() == null) {
            throw new IllegalArgumentException("Please select a valid need.");
        }
        manager.rejectNeed(beneficiary, need);
        try {
            repository.updateNeedStatus(need.getId(), need.getStatus());
        } catch (RuntimeException e) {
            manager.undoLastAction();
            throw e;
        }
    }

    /**
     * Changes a need's status to PENDING, APPROVED, or REJECTED using the Command pattern.
     * If the need was previously COVERED, allocated funds are refunded to {@link OrganizationFund}
     * and allocated food/clothing items are returned to AVAILABLE inventory.
     *
     * @return {@code true} if an existing fulfillment was reverted back to stock/funds.
     */
    public boolean changeNeedStatus(Beneficiary beneficiary, Need need, NeedStatus targetStatus) {
        if (need == null || need.getId() == null) {
            throw new IllegalArgumentException("Please select a valid need.");
        }
        if (targetStatus == null) {
            throw new IllegalArgumentException("Please choose a target status.");
        }
        if (targetStatus == NeedStatus.COVERED) {
            throw new IllegalStateException("To mark a need COVERED, approve it first and fulfill it with funds or inventory.");
        }
        if (need.getStatus() == targetStatus) {
            throw new IllegalStateException("This request is already " + targetStatus + ".");
        }

        if (need.getStatus() == NeedStatus.PENDING && targetStatus == NeedStatus.APPROVED) {
            approveNeed(beneficiary, need);
            return false;
        }
        if (need.getStatus() == NeedStatus.PENDING && targetStatus == NeedStatus.REJECTED) {
            rejectNeed(beneficiary, need);
            return false;
        }

        boolean wasCovered = need.getStatus() == NeedStatus.COVERED;
        Double refund = null;
        List<Long> foodIds = List.of();
        List<Long> clothingIds = List.of();
        OrganizationFund fund = null;

        if (wasCovered) {
            if (need instanceof FinancialNeed fn) {
                refund = fn.getAllocatedAmount();
                fund = fundRepository.getFund();
            } else if (need instanceof FoodNeed fn) {
                foodIds = fn.getAllocatedItems().stream().map(FoodItem::getId).toList();
            } else if (need instanceof ClothingNeed cn) {
                clothingIds = cn.getAllocatedItems().stream().map(ClothingItem::getId).toList();
            }
        }

        manager.changeNeedStatus(beneficiary, need, targetStatus, fund);
        try {
            if (wasCovered) {
                repository.revertFulfillment(need.getId(), targetStatus, refund, foodIds, clothingIds);
            } else {
                repository.updateNeedStatus(need.getId(), targetStatus);
            }
            return wasCovered;
        } catch (RuntimeException e) {
            manager.undoLastAction();
            throw e;
        }
    }

    /** Step 2 (Financial): Fulfill an APPROVED FinancialNeed from {@link OrganizationFund}. */
    public void fulfillFinancialNeed(Beneficiary beneficiary, FinancialNeed need, double amountEGP) {
        validateBeneficiary(beneficiary);
        if (need == null || need.getId() == null) {
            throw new IllegalArgumentException("Select an APPROVED financial need to fulfill.");
        }
        OrganizationFund fund = fundRepository.getFund();
        manager.fulfillFinancialNeed(beneficiary, need, fund, amountEGP);
        try {
            repository.saveFinancialFulfillment(need.getId(), amountEGP, need.getFulfilledAt());
        } catch (RuntimeException e) {
            manager.undoLastAction();
            throw e;
        }
    }

    /** Step 2 (Food): Fulfill an APPROVED FoodNeed using AVAILABLE {@link FoodItem}s. */
    public void fulfillFoodNeed(Beneficiary beneficiary, FoodNeed need, List<FoodItem> items) {
        validateBeneficiary(beneficiary);
        if (need == null || need.getId() == null) {
            throw new IllegalArgumentException("Select an APPROVED food need to fulfill.");
        }
        manager.fulfillFoodNeed(beneficiary, need, items);
        List<Long> foodIds = items.stream().map(FoodItem::getId).toList();
        try {
            repository.saveFoodFulfillment(need.getId(), foodIds, need.getFulfilledAt());
        } catch (RuntimeException e) {
            manager.undoLastAction();
            throw e;
        }
    }

    /** Step 2 (Clothing): Fulfill an APPROVED ClothingNeed using AVAILABLE {@link ClothingItem}s. */
    public void fulfillClothingNeed(Beneficiary beneficiary, ClothingNeed need, List<ClothingItem> items) {
        validateBeneficiary(beneficiary);
        if (need == null || need.getId() == null) {
            throw new IllegalArgumentException("Select an APPROVED clothing need to fulfill.");
        }
        manager.fulfillClothingNeed(beneficiary, need, items);
        List<Long> clothingIds = items.stream().map(ClothingItem::getId).toList();
        try {
            repository.saveClothingFulfillment(need.getId(), clothingIds, need.getFulfilledAt());
        } catch (RuntimeException e) {
            manager.undoLastAction();
            throw e;
        }
    }

    /**
     * Undoes the last command in the manager's {@code CommandInvoker} and syncs all changes to DB.
     */
    public String undoLastAction() {
        List<IManagerCommand> history = manager.getInvoker().getHistory();
        if (history.isEmpty()) {
            return null;
        }
        IManagerCommand last = history.get(history.size() - 1);
        manager.undoLastAction();

        if (last instanceof ApproveNeedCommand cmd && cmd.getNeed() != null && cmd.getNeed().getId() != null) {
            repository.updateNeedStatus(cmd.getNeed().getId(), cmd.getNeed().getStatus());
        } else if (last instanceof RejectNeedCommand cmd && cmd.getNeed() != null && cmd.getNeed().getId() != null) {
            repository.updateNeedStatus(cmd.getNeed().getId(), cmd.getNeed().getStatus());
        } else if (last instanceof FulfillNeedCommand cmd && cmd.getNeed() != null && cmd.getNeed().getId() != null) {
            Double refund = cmd.getFund() != null ? cmd.getAmount() : null;
            List<Long> foodIds = cmd.getFoodItems().stream().map(FoodItem::getId).toList();
            List<Long> clothingIds = cmd.getClothingItems().stream().map(ClothingItem::getId).toList();
            repository.revertFulfillment(cmd.getNeed().getId(), cmd.getNeed().getStatus(),
                    refund, foodIds, clothingIds);
        } else if (last instanceof ChangeNeedStatusCommand cmd && cmd.getNeed() != null && cmd.getNeed().getId() != null) {
            if (cmd.wasCovered()) {
                Need restored = cmd.getNeed();
                if (restored instanceof FinancialNeed && cmd.getRefundedAmount() != null) {
                    repository.saveFinancialFulfillment(restored.getId(), cmd.getRefundedAmount(), restored.getFulfilledAt());
                } else if (restored instanceof FoodNeed && !cmd.getReleasedFoodItems().isEmpty()) {
                    repository.saveFoodFulfillment(restored.getId(),
                            cmd.getReleasedFoodItems().stream().map(FoodItem::getId).toList(),
                            restored.getFulfilledAt());
                } else if (restored instanceof ClothingNeed && !cmd.getReleasedClothingItems().isEmpty()) {
                    repository.saveClothingFulfillment(restored.getId(),
                            cmd.getReleasedClothingItems().stream().map(ClothingItem::getId).toList(),
                            restored.getFulfilledAt());
                }
            } else {
                repository.updateNeedStatus(cmd.getNeed().getId(), cmd.getNeed().getStatus());
            }
        } else if (last instanceof ReceiveDonationCommand cmd
                && cmd.getDonation() != null && cmd.getDonation().getDonationId() != null) {
            List<Long> foodIds = cmd.getActivatedFoodItems().stream().map(FoodItem::getId).toList();
            List<Long> clothingIds = cmd.getActivatedClothingItems().stream().map(ClothingItem::getId).toList();
            repository.restoreInKindDonationStatus(
                    cmd.getDonation().getDonationId(), cmd.getDonation().getStatus(), foodIds, clothingIds);
        } else if (last instanceof CancelDonationCommand cmd
                && cmd.getDonation() != null && cmd.getDonation().getDonationId() != null) {
            repository.restoreInKindDonationStatus(
                    cmd.getDonation().getDonationId(), cmd.getDonation().getStatus(), List.of(), List.of());
        }

        return last.getDescription();
    }

    public List<IManagerCommand> getCommandHistory() {
        return manager.getInvoker().getHistory();
    }

    // ─── Impact Reports (Decorator Pattern) ───────────────────────────────────

    public String generateImpactReport(Beneficiary beneficiary,
                                       boolean includeNeeds,
                                       boolean includeReceived,
                                       boolean includeSummary) {
        IBeneficiaryReport report = buildReportDecoratorChain(includeNeeds, includeReceived, includeSummary);
        return manager.generateReport(beneficiary, report);
    }

    /**
     * Generates a system-wide impact report across all beneficiaries using the dedicated
     * {@link IAllBeneficiariesReport} Decorator chain.
     */
    public String generateAllBeneficiariesReport(List<Beneficiary> beneficiaries,
                                                 boolean includeOverallCoverage,
                                                 boolean includeFinancialAid,
                                                 boolean includeFoodAid,
                                                 boolean includeClothingAid) {
        IAllBeneficiariesReport report = new BaseAllBeneficiariesReport();
        if (includeOverallCoverage) {
            report = new OverallCoverageDecorator(report);
        }
        if (includeFinancialAid) {
            report = new FinancialAidReportDecorator(report);
        }
        if (includeFoodAid) {
            report = new FoodAidReportDecorator(report);
        }
        if (includeClothingAid) {
            report = new ClothingAidReportDecorator(report);
        }
        return manager.generateAllBeneficiariesReport(beneficiaries, report);
    }

    private static IBeneficiaryReport buildReportDecoratorChain(boolean includeNeeds,
                                                                boolean includeReceived,
                                                                boolean includeSummary) {
        IBeneficiaryReport report = new BaseBeneficiaryReport();
        if (includeNeeds) {
            report = new NeedsSectionDecorator(report);
        }
        if (includeReceived) {
            report = new ReceivedSectionDecorator(report);
        }
        if (includeSummary) {
            report = new CoverageSummaryDecorator(report);
        }
        return report;
    }

    public BeneficiaryManager getManager() {
        return manager;
    }
}
