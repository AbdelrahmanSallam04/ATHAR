package com.nonprofit.pattern.template.donation;

import com.nonprofit.model.FoodItem;
import com.nonprofit.model.enums.FulfillmentMethod;
import com.nonprofit.model.Receipt;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Concrete class of the Template Method pattern: a food donation.
 * Uses the default fulfillment and status steps from {@link Donation}.
 */
@Entity
@Table(name = "food_donation")
public class FoodDonation extends Donation {

    @OneToMany(mappedBy = "donation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FoodItem> items = new ArrayList<>();

    public FoodDonation() {
    }

    public void addItem(FoodItem item) {
        item.setDonation(this);
        items.add(item);
    }

    public void removeItem(FoodItem item) {
        items.remove(item);
        item.setDonation(null);
    }

    public int getTotalItemsCount() {
        return items != null ? items.size() : 0;
    }

    public boolean hasPerishableItems() {
        return items.stream().anyMatch(FoodItem::isPerishable);
    }

    // ----- Template Method steps -----

    @Override
    protected boolean validate() {
        if (items == null || items.isEmpty()) {
            return reject("At least one food item must be added.");
        }
        return true;
    }

    @Override
    protected void collect() {
        System.out.println("Registered " + getTotalItemsCount() + " food units"
                + (hasPerishableItems() ? " (includes perishable items)" : "") + ".");
    }

    @Override
    protected Receipt buildReceipt() {
        String description = "Food Donation (" + getTotalItemsCount() + " items/units): " + describeItems();

        String details;
        if (fulfillmentMethod == FulfillmentMethod.COURIER_PICKUP) {
            details = "Courier pickup scheduled from: " + pickupAddress.getFormattedAddress()
                    + (hasPerishableItems() ? " [EXPRESS: Perishable items included]" : "")
                    + " | Our team will contact you within 24-48 hours.";
        } else {
            details = "Please drop off items at ATHAR Food Distribution Hub: 12 El-Thawra St, Heliopolis. "
                    + "Working hours: Sun-Thu 9am-5pm. Show your Donation ID at reception.";
        }

        return new Receipt(donor.getName(), 0.0, getFulfillmentTitle(), description, details);
    }

    private String describeItems() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (FoodItem item : items) {
            counts.merge(item.getSummary(), 1, Integer::sum);
        }
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (i++ > 0) sb.append(", ");
            sb.append(entry.getValue()).append("x ").append(entry.getKey());
        }
        return sb.toString();
    }

    // ----- Self-description -----

    @Override
    public String getTypeLabel() {
        return "Food";
    }

    @Override
    public String getSummary() {
        return getTotalItemsCount() + " units: " + describeItems();
    }

    @Override
    public int getItemCount() {
        return getTotalItemsCount();
    }

    public List<FoodItem> getItems() {
        return items;
    }

    public void setItems(List<FoodItem> items) {
        this.items = items;
    }
}
