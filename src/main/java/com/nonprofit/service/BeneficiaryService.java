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
import com.nonprofit.pattern.command.FulfillNeedCommand;
import com.nonprofit.pattern.command.IManagerCommand;
import com.nonprofit.pattern.command.RejectNeedCommand;
import com.nonprofit.pattern.decorator.BaseBeneficiaryReport;
import com.nonprofit.pattern.decorator.CoverageSummaryDecorator;
import com.nonprofit.pattern.decorator.IBeneficiaryReport;
import com.nonprofit.pattern.decorator.NeedsSectionDecorator;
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

    // â”€â”€â”€ Queries â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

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

    public void markDonationReceived(Long donationId) {
        repository.markInKindDonationReceived(donationId);
    }

    public void cancelDonation(Long donationId) {
        repository.cancelInKindDonation(donationId);
    }

    public List<FoodItem> getAvailableFoodItems(FoodType filterType) {
        return repository.findAvailableFoodItems(filterType);
    }

    public List<ClothingItem> getAvailableClothingItems(ClothingCategory category,
                                                        GenderCategory gender,
                                                        ClothingSize size) {
        return repository.findAvailableClothingItems(category, gender, size);
    }

    // â”€â”€â”€ Structured Beneficiary Need Requests (Polymorphic Need Subclasses) â”€â”€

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

    // â”€â”€â”€ Manager Actions (Two-Step Command Pattern) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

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
        }

        return last.getDescription();
    }

    public List<IManagerCommand> getCommandHistory() {
        return manager.getInvoker().getHistory();
    }

    // â”€â”€â”€ Impact Reports (Decorator Pattern) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    public String generateImpactReport(Beneficiary beneficiary,
                                       boolean includeNeeds,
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
        return manager.generateReport(beneficiary, report);
    }

    public BeneficiaryManager getManager() {
        return manager;
    }
}
