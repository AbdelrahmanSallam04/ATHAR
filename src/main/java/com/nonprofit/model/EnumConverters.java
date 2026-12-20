package com.nonprofit.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Resilient JPA converters for item enums.
 * Always writes canonical enum names (e.g. "T_SHIRT", "UNISEX", "OIL"),
 * while safely parsing legacy/display strings if another client wrote older labels.
 */
public final class EnumConverters {

    private EnumConverters() {
    }

    @Converter
    public static class ClothingCategoryConverter implements AttributeConverter<ClothingCategory, String> {
        @Override
        public String convertToDatabaseColumn(ClothingCategory value) {
            return value != null ? value.name() : null;
        }

        @Override
        public ClothingCategory convertToEntityAttribute(String dbValue) {
            if (dbValue == null || dbValue.isBlank()) return null;
            String norm = dbValue.trim().toUpperCase();
            try {
                return ClothingCategory.valueOf(norm);
            } catch (IllegalArgumentException ignored) {
                if (norm.contains("SHOE") || norm.contains("FOOT")) return ClothingCategory.SHOES;
                if (norm.contains("PANT") || norm.contains("TROUSER")) return ClothingCategory.PANTS;
                if (norm.contains("T-SHIRT") || norm.contains("TSHIRT")) return ClothingCategory.T_SHIRT;
                if (norm.contains("SHIRT") || norm.contains("BLOUSE")) return ClothingCategory.SHIRT;
                if (norm.contains("HOODIE") || norm.contains("SWEATER")) return ClothingCategory.HOODIE;
                if (norm.contains("JACKET") || norm.contains("COAT") || norm.contains("WINTER")) return ClothingCategory.JACKET;
                if (norm.contains("SHORT")) return ClothingCategory.SHORTS;
                return ClothingCategory.T_SHIRT;
            }
        }
    }

    @Converter
    public static class GenderCategoryConverter implements AttributeConverter<GenderCategory, String> {
        @Override
        public String convertToDatabaseColumn(GenderCategory value) {
            return value != null ? value.name() : null;
        }

        @Override
        public GenderCategory convertToEntityAttribute(String dbValue) {
            if (dbValue == null || dbValue.isBlank()) return GenderCategory.UNISEX;
            String norm = dbValue.trim().toUpperCase();
            try {
                return GenderCategory.valueOf(norm);
            } catch (IllegalArgumentException ignored) {
                if (norm.contains("WOMEN") || norm.contains("FEMALE")) return GenderCategory.WOMEN;
                if (norm.contains("MEN") || norm.contains("MALE")) return GenderCategory.MEN;
                if (norm.contains("KID") || norm.contains("CHILD") || norm.contains("BABY")) return GenderCategory.KIDS;
                return GenderCategory.UNISEX;
            }
        }
    }

    @Converter
    public static class ClothingSizeConverter implements AttributeConverter<ClothingSize, String> {
        @Override
        public String convertToDatabaseColumn(ClothingSize value) {
            return value != null ? value.name() : null;
        }

        @Override
        public ClothingSize convertToEntityAttribute(String dbValue) {
            if (dbValue == null || dbValue.isBlank()) return ClothingSize.M;
            String norm = dbValue.trim().toUpperCase();
            try {
                return ClothingSize.valueOf(norm);
            } catch (IllegalArgumentException ignored) {
                if (norm.contains("KID")) return ClothingSize.KIDS;
                if (norm.contains("XXL")) return ClothingSize.XXL;
                if (norm.contains("XL")) return ClothingSize.XL;
                if (norm.contains("XS")) return ClothingSize.XS;
                return ClothingSize.M;
            }
        }
    }

    @Converter
    public static class FoodTypeConverter implements AttributeConverter<FoodType, String> {
        @Override
        public String convertToDatabaseColumn(FoodType value) {
            return value != null ? value.name() : null;
        }

        @Override
        public FoodType convertToEntityAttribute(String dbValue) {
            if (dbValue == null || dbValue.isBlank()) return null;
            String norm = dbValue.trim().toUpperCase();
            try {
                return FoodType.valueOf(norm);
            } catch (IllegalArgumentException ignored) {
                if (norm.contains("OIL")) return FoodType.OIL;
                if (norm.contains("MILK") || norm.contains("FORMULA")) return FoodType.MILK;
                if (norm.contains("EGG")) return FoodType.EGGS;
                if (norm.contains("BUTTER")) return FoodType.BUTTER;
                if (norm.contains("PASTA")) return FoodType.PASTA;
                if (norm.contains("RICE")) return FoodType.RICE;
                if (norm.contains("CHICKEN")) return FoodType.CHICKEN;
                if (norm.contains("MEAT") || norm.contains("BEEF")) return FoodType.MEAT;
                return FoodType.RICE;
            }
        }
    }
}
