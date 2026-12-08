package com.example.moneymanager;

import java.text.NumberFormat;
import java.util.Locale;

public class Transaction {
    static final String OTHER_CATEGORY = "Lainnya";
    static final String[] CATEGORIES = {
            "Makanan dan minuman", "Transportasi", "Belanja", "Pendidikan", "Hiburan",
            "Kesehatan", OTHER_CATEGORY
    };
    static final String[] INCOME_CATEGORIES = {
            "Gaji", "Bonus & THR", "Freelance & Usaha", "Uang Saku",
            "Investasi & Dividen", "Hadiah & Cashback", OTHER_CATEGORY
    };

    static String[] categoriesFor(boolean income) {
        return income ? INCOME_CATEGORIES : CATEGORIES;
    }

    static String[] allCategories() {
        String[] all = new String[CATEGORIES.length + INCOME_CATEGORIES.length - 1];
        int index = 0;
        for (String category : CATEGORIES) {
            if (!OTHER_CATEGORY.equals(category)) {
                all[index++] = category;
            }
        }
        for (String category : INCOME_CATEGORIES) {
            if (!OTHER_CATEGORY.equals(category)) {
                all[index++] = category;
            }
        }
        all[index] = OTHER_CATEGORY;
        return all;
    }

    static boolean isCategoryFor(String category, boolean income) {
        if (category == null || category.trim().isEmpty()) return false;
        String canonical = displayCategory(category.trim());
        for (String candidate : categoriesFor(income)) {
            if (candidate.equals(canonical)) return true;
        }
        return false;
    }

    static String displayCategory(String category) {
        if (category == null) return "";
        switch (category) {
            case "Makanan": return "Makanan dan minuman";
            case "Kebutuhan Rumah":
            case "Pakaian": return "Belanja";
            default: return category;
        }
    }
    public long id;
    public String userId = SessionManager.GUEST_USER_ID;
    public long walletId = 1;
    public boolean isTransfer;
    public String date;      // yyyy-MM-dd
    public long amount;
    public boolean income;
    public String category = OTHER_CATEGORY;
    public String method;    // "Cash" / "Card"
    public String notes;
    public String title;
    public String store;
    public String location;
    public Double latitude;
    public Double longitude;
    public String photoPath; // nullable

    public static String rupiah(Number value) {
        NumberFormat nf = NumberFormat.getCurrencyInstance(new Locale("in", "ID"));
        nf.setMaximumFractionDigits(0);
        return nf.format(value);
    }
}
