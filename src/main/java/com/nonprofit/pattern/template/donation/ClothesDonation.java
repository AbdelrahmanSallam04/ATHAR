package com.nonprofit.pattern.template.donation;

import com.nonprofit.model.ClothingItem;
import com.nonprofit.model.enums.FulfillmentMethod;
import com.nonprofit.model.Receipt;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Concrete class of the Template Method pattern: a clothes donation.
 * Uses the default fulfillment and status steps from {@link Donation}.
 */
@Entity
@Table(name = "clothes_donation")
public class ClothesDonation extends Donation {

    @OneToMany(mappedBy = "donation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ClothingItem> items = new ArrayList<>();

    public ClothesDonation() {
    }

    public void addItem(ClothingItem item) {
        item.setDonation(this);
        items.add(item);
    }

    public void removeItem(ClothingItem item) {
        items.remove(item);
        item.setDonation(null);
    }

    public int getTotalItemsCount() {
        return items != null ? items.size() : 0;
    }

    // ----- Template Method steps -----

    @Override
    protected boolean validate() {
        if (items == null || items.isEmpty()) {
            return reject("At least one clothing item must be added.");
        }
        return true;
    }

    @Override
    protected void collect() {
        System.out.println("Registered " + getTotalItemsCount() + " clothing items.");
    }

    @Override
    protected Receipt buildReceipt() {
        String description = "Clothes Donation (" + getTotalItemsCount() + " items): " + describeItems();

        String details;
        if (fulfillmentMethod == FulfillmentMethod.COURIER_PICKUP) {
            details = "Courier pickup scheduled from: " + pickupAddress.getFormattedAddress()
                    + " | Our team will contact you within 48 hours.";
        } else {
            details = "Please drop off items at ATHAR Main Center: 12 El-Thawra St, Heliopolis. "
                    + "Working hours: Sun-Thu 9am-5pm. Show your Donation ID at reception.";
        }

        return new Receipt(donor.getName(), 0.0, getFulfillmentTitle(), description, details);
    }

    private String describeItems() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (ClothingItem item : items) {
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
        return "Clothes";
    }

    @Override
    public String getSummary() {
        return getTotalItemsCount() + " items: " + describeItems();
    }

    @Override
    public int getItemCount() {
        return getTotalItemsCount();
    }

    public List<ClothingItem> getItems() {
        return items;
    }

    public void setItems(List<ClothingItem> items) {
        this.items = items;
    }
}
